package com.dhoon.transfertracker.internal.post.sync.service;

import com.dhoon.transfertracker.external.openai.client.OpenAiClient;
import com.dhoon.transfertracker.external.openai.dto.request.TranslationTarget;
import com.dhoon.transfertracker.external.openai.dto.response.TranslationResult;
import com.dhoon.transfertracker.internal.post.domain.PostSyncStep;
import com.dhoon.transfertracker.internal.post.notification.PostMemberNotificationService;
import com.dhoon.transfertracker.internal.post.record.TeamAssignPostTarget;
import com.dhoon.transfertracker.internal.post.record.TeamAssignPostResult;
import com.dhoon.transfertracker.internal.post.record.TeamAssignPostsResult;
import com.dhoon.transfertracker.internal.post.record.TeamAssignPostsTarget;
import com.dhoon.transfertracker.internal.post.sync.event.PostEventData;
import com.dhoon.transfertracker.etc.monitoring.PostRetryMetrics;
import com.dhoon.transfertracker.etc.monitoring.PostSyncMetrics;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Function;

import static com.dhoon.transfertracker.internal.post.sync.service.PostSaveTxService.ClaimMode;
import static com.dhoon.transfertracker.internal.post.sync.service.PostSaveTxService.StepClaim;

@Slf4j
@Service
@RequiredArgsConstructor
public class PostProcessingService {

    private static final int BATCH_SIZE = 20;
    private static final int MAX_RETRIES = 3;
    private static final int RETRY_DELAY_MINUTES = 5;
    private static final int STALE_MINUTES = 30;

    private final PostSaveTxService txService;
    private final PostSyncMetrics postSyncMetrics;
    private final PostRetryMetrics postRetryMetrics;
    private final OpenAiClient openAiClient;
    private final PostMemberNotificationService postMemberNotificationService;

    private final PostNewsAnalysisOrchestrationService newsAnalysis;

    public void process(List<PostEventData> posts) {
        List<Long> ids = posts.stream().map(PostEventData::postId).distinct().toList();
        for (int i = 0; i < ids.size(); i += BATCH_SIZE) {
            processFrom(PostSyncStep.ASSIGN, ids.subList(i, Math.min(i + BATCH_SIZE, ids.size())),
                    ClaimMode.NEW);
        }
    }

    // An independent scheduler can resume saved posts even if ingestion skips their external IDs.
    public void recoverIncompletePosts() {
        LocalDateTime now = LocalDateTime.now();
        for (PostSyncStep step : PostSyncStep.values()) {
            List<Long> ids = txService.getRecoveryIds(step, now.minusMinutes(RETRY_DELAY_MINUTES),
                    now.minusMinutes(STALE_MINUTES), MAX_RETRIES, BATCH_SIZE);
            if (!ids.isEmpty()) {
                log.info("게시물 복구 대상. step={}, postIds={}", step, ids);
                processFrom(step, ids, ClaimMode.RECOVERY);
            }
        }
    }

    private List<Long> processFrom(PostSyncStep first, List<Long> ids, ClaimMode mode) {
        return processClaimedFrom(first, claim(ids, first, mode));
    }

    private List<Long> processClaimedFrom(PostSyncStep first, List<StepClaim> claims) {
        return switch (first) {
            case ASSIGN -> processFrom(PostSyncStep.TRANSLATE, executeAssign(claims), ClaimMode.NEW);
            case TRANSLATE -> processFrom(PostSyncStep.NOTIFICATION, executeTranslate(claims), ClaimMode.NEW);
            case NOTIFICATION -> executeNotification(claims);
        };
    }

    private List<StepClaim> claim(List<Long> ids, PostSyncStep step, ClaimMode mode) {
        LocalDateTime now = LocalDateTime.now();
        List<StepClaim> claims = new ArrayList<>();
        for (Long id : ids) {
            try {
                txService.claimStep(id, step, mode, now.minusMinutes(RETRY_DELAY_MINUTES),
                                now.minusMinutes(STALE_MINUTES), MAX_RETRIES)
                        .ifPresent(claims::add);
            } catch (RuntimeException e) {
                log.error("게시물 상태 선점 실패. postId={}, step={}", id, step, e);
            }
        }
        return claims;
    }

    private List<Long> executeAssign(List<StepClaim> claims) {
        if (claims.isEmpty()) {
            return List.of();
        }
        List<TeamAssignPostResult> results;
        try {
            TeamAssignPostsResult response = openAiClient.classifyTeamsAndPlayers(
                    new TeamAssignPostsTarget(claims.stream()
                            .map(c -> new TeamAssignPostTarget(c.postId(), c.content())).toList()));
            results = response == null ? null : response.posts();
        } catch (RuntimeException e) {
            claims.forEach(c -> fail(c, e));
            return List.of();
        }
        return applyResults(claims, results, TeamAssignPostResult::postId,
                (claim, result) -> {
                    txService.completeAssignment(claim,
                            TransferCandidateReviewService.review(txService, openAiClient, claim.content(), result));
                    try {
                        if (newsAnalysis != null) newsAnalysis.analyze(claim.postId(), claim.content());
                    } catch (RuntimeException e) {
                        log.warn("Independent news analysis failed postId={}", claim.postId(), e);
                    }
                });
    }

    private List<Long> executeTranslate(List<StepClaim> claims) {
        if (claims.isEmpty()) {
            return List.of();
        }
        List<TranslationResult> results;
        try {
            var response = openAiClient.translate(claims.stream()
                    .map(c -> new TranslationTarget(c.postId(), c.content())).toList());
            results = response == null ? null : response.getPosts();
        } catch (RuntimeException e) {
            claims.forEach(c -> fail(c, e));
            return List.of();
        }
        return applyResults(claims, results, TranslationResult::getPostId,
                (claim, result) -> txService.completeTranslation(claim, result));
    }

    private <T> List<Long> applyResults(List<StepClaim> claims, List<T> results,
                                        Function<T, Long> idOf,
                                        java.util.function.BiConsumer<StepClaim, T> apply) {
        Set<Long> requested = new HashSet<>();
        claims.forEach(c -> requested.add(c.postId()));
        Map<Long, T> matched = new HashMap<>();
        Set<Long> duplicates = new HashSet<>();
        if (results != null) {
            for (T result : results) {
                Long id = result == null ? null : idOf.apply(result);
                if (!requested.contains(id)) {
                    log.warn("OpenAI 응답에서 요청하지 않은 게시물 ID 무시. postId={}", id);
                    continue;
                }
                if (matched.putIfAbsent(id, result) != null) {
                    duplicates.add(id);
                }
            }
        }

        List<Long> completed = new ArrayList<>();
        for (StepClaim claim : claims) {
            if (!matched.containsKey(claim.postId()) || duplicates.contains(claim.postId())) {
                fail(claim, new IllegalStateException(duplicates.contains(claim.postId())
                        ? "Duplicate OpenAI result ID" : "Missing OpenAI result ID"));
                continue;
            }
            if (execute(claim, c -> apply.accept(c, matched.get(c.postId())))) {
                completed.add(claim.postId());
            }
        }
        return completed;
    }

    private List<Long> executeNotification(List<StepClaim> claims) {
        List<Long> completed = new ArrayList<>();
        for (StepClaim claim : claims) {
            if (execute(claim, c -> {
                postMemberNotificationService.sendNotification(List.of(c.postId()));
                txService.completeNotification(c);
            })) {
                completed.add(claim.postId());
            }
        }
        return completed;
    }

    private boolean execute(StepClaim claim, Consumer<StepClaim> task) {
        try {
            task.accept(claim);
        } catch (RuntimeException e) {
            fail(claim, e);
            return false;
        }
        postSyncMetrics.success(claim.step());
        return true;
    }

    private void fail(StepClaim claim, RuntimeException failure) {
        log.error("게시물 처리 실패. postId={}, step={}, attempt={}",
                claim.postId(), claim.step(), claim.attempt(), failure);
        try {
            if (txService.failClaim(claim, failure.getClass().getSimpleName()
                    + ": " + (failure.getMessage() == null ? "" : failure.getMessage()))) {
                postSyncMetrics.failure(claim.step());
            }
        } catch (RuntimeException recordingFailure) {
            log.error("게시물 실패 상태 기록 실패. postId={}, step={}",
                    claim.postId(), claim.step(), recordingFailure);
        }
    }

    public void retryPost(Long postId) {
        PostSaveTxService.PostRetryData data = txService.getPostRetryData(postId);
        PostSyncStep step = data.step();
        if (step == PostSyncStep.NOTIFICATION) {
            throw new IllegalStateException("Notification delivery must be reviewed before replay");
        }
        List<StepClaim> claims = claim(List.of(postId), step, ClaimMode.MANUAL);
        if (claims.isEmpty()) {
            throw new IllegalStateException("Post is not eligible for retry");
        }
        postRetryMetrics.accepted(step);
        List<Long> completed = processClaimedFrom(step, claims);
        if (completed.contains(postId)) {
            postRetryMetrics.completed(step);
        } else {
            postRetryMetrics.failed(step);
            throw new IllegalStateException("Post retry did not complete");
        }
    }
}
