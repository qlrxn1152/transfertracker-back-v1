package com.dhoon.transfertracker.internal.post.sync.service;

import com.dhoon.transfertracker.external.openai.client.OpenAiClient;
import com.dhoon.transfertracker.internal.post.domain.Post;
import com.dhoon.transfertracker.internal.post.domain.PostSyncStatusType;
import com.dhoon.transfertracker.internal.post.record.TeamAssignPostResult;
import com.dhoon.transfertracker.internal.post.record.TeamAssignPostTarget;
import com.dhoon.transfertracker.internal.post.record.TeamAssignPostsResult;
import com.dhoon.transfertracker.internal.post.record.TeamAssignPostsTarget;
import com.dhoon.transfertracker.internal.post.repository.PostRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Mapping-only recovery for posts saved before the current post-processing
 * pipeline existed. Translation, sync status, and FCM delivery are excluded.
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class PostMappingBackfillService {

    private static final int DEFAULT_BATCH_SIZE = 25;
    private static final int MAX_BATCH_SIZE = 25;

    private final PostRepository postRepository;
    private final PostSaveTxService postSaveTxService;
    private final OpenAiClient openAiClient;

    public PostMappingBackfillResult backfill(Long afterPostId, Integer requestedBatchSize) {
        long cursor = afterPostId == null ? 0L : Math.max(afterPostId, 0L);
        int batchSize = requestedBatchSize == null
                ? DEFAULT_BATCH_SIZE
                : Math.clamp(requestedBatchSize, 1, MAX_BATCH_SIZE);

        List<Post> candidates = postRepository.findMappingBackfillTargets(
                cursor,
                PageRequest.of(0, batchSize + 1)
        );
        if (candidates.isEmpty()) {
            return PostMappingBackfillResult.empty(cursor);
        }

        boolean completed = candidates.size() <= batchSize;
        List<Post> posts = completed ? candidates : candidates.subList(0, batchSize);
        List<TeamAssignPostTarget> targets = posts.stream()
                .map(post -> new TeamAssignPostTarget(post.getId(), post.getContent()))
                .toList();

        TeamAssignPostsResult assignments = openAiClient.classifyTeamsAndPlayers(new TeamAssignPostsTarget(targets));
        Map<Long, TeamAssignPostResult> assignmentByPostId = validateAndIndexResults(posts, assignments);

        int createdTeamMappings = 0;
        int createdPlayerMappings = 0;
        int mappedPosts = 0;
        for (Post post : posts) {
            PostSaveTxService.PostMappingAssignmentCount count =
                    postSaveTxService.assignTeamPlayerForBackfill(assignmentByPostId.get(post.getId()));
            createdTeamMappings += count.createdTeamMappings();
            createdPlayerMappings += count.createdPlayerMappings();
            if (count.createdTeamMappings() + count.createdPlayerMappings() > 0) {
                mappedPosts++;
            }
        }

        long nextAfterPostId = posts.getLast().getId();
        log.info(
                "Legacy post mapping backfill complete. targets={}, mappedPosts={}, teamMappings={}, playerMappings={}, nextAfterPostId={}",
                posts.size(), mappedPosts, createdTeamMappings, createdPlayerMappings, nextAfterPostId
        );

        return new PostMappingBackfillResult(
                posts.size(),
                mappedPosts,
                createdTeamMappings,
                createdPlayerMappings,
                nextAfterPostId,
                completed
        );
    }

    public TransferPreviewBackfillResult backfillTransferPreviews(Long afterPostId, Integer requestedBatchSize) {
        long cursor = afterPostId == null ? 0L : Math.max(afterPostId, 0L);
        int size = requestedBatchSize == null ? DEFAULT_BATCH_SIZE : Math.clamp(requestedBatchSize, 1, MAX_BATCH_SIZE);
        List<Post> candidates = postRepository.findTransferPreviewBackfillTargets(cursor,
                PostSyncStatusType.COMPLETED, PageRequest.of(0, size + 1));
        if (candidates.isEmpty()) return new TransferPreviewBackfillResult(0, 0, cursor, true);
        boolean completed = candidates.size() <= size;
        List<Post> posts = completed ? candidates : candidates.subList(0, size);
        var targets = posts.stream().map(post -> new TeamAssignPostTarget(post.getId(), post.getContent())).toList();
        var assignments = openAiClient.classifyTeamsAndPlayers(new TeamAssignPostsTarget(targets));
        var results = validateAndIndexResults(posts, assignments);
        int enriched = 0;
        for (Post post : posts) {
            var result = results.get(post.getId());
            if (result.transferContext() == null) {
                try {
                    var retry = openAiClient.classifyTeamsAndPlayers(new TeamAssignPostsTarget(
                            List.of(new TeamAssignPostTarget(post.getId(), post.getContent()))));
                    var recovered = validateAndIndexResults(List.of(post), retry).get(post.getId());
                    if (recovered.transferContext() != null) result = recovered;
                } catch (RuntimeException e) {
                    log.warn("transfer_context_retry_failed postId={} error={}", post.getId(), e.getClass().getSimpleName());
                }
            }
            var reviewed = TransferCandidateReviewService.review(postSaveTxService, openAiClient, post.getContent(), result);
            if (postSaveTxService.assignTransferPreviewForBackfill(reviewed)) enriched++;
        }
        log.info("transfer_preview_backfill targetedPosts={} enrichedPosts={} nextAfterPostId={} completed={}",
                posts.size(), enriched, posts.getLast().getId(), completed);
        return new TransferPreviewBackfillResult(posts.size(), enriched, posts.getLast().getId(), completed);
    }

    public record TransferPreviewBackfillResult(int targetedPosts, int enrichedPosts,
            long nextAfterPostId, boolean completed) {}

    private Map<Long, TeamAssignPostResult> validateAndIndexResults(
            List<Post> posts,
            TeamAssignPostsResult assignments
    ) {
        if (assignments == null || assignments.posts() == null) {
            throw new IllegalStateException("게시물 매핑 결과가 없습니다.");
        }

        Set<Long> targetPostIds = posts.stream().map(Post::getId).collect(Collectors.toSet());
        Map<Long, TeamAssignPostResult> results = new HashMap<>();
        for (TeamAssignPostResult result : assignments.posts()) {
            if (result == null || result.postId() == null || !targetPostIds.contains(result.postId())
                    || results.put(result.postId(), result) != null) {
                throw new IllegalStateException("게시물 매핑 결과의 postId가 올바르지 않습니다.");
            }
            if (result.teamNames() == null || result.playerNames() == null) {
                throw new IllegalStateException("게시물 매핑 결과에 팀 또는 선수 목록이 없습니다.");
            }
        }

        if (!results.keySet().equals(targetPostIds)) {
            Set<Long> missingPostIds = new HashSet<>(targetPostIds);
            missingPostIds.removeAll(results.keySet());
            throw new IllegalStateException("게시물 매핑 결과가 일부 누락되었습니다. missingPostIds=" + missingPostIds);
        }
        return results;
    }

    public record PostMappingBackfillResult(
            int targetedPosts,
            int mappedPosts,
            int createdTeamMappings,
            int createdPlayerMappings,
            long nextAfterPostId,
            boolean completed
    ) {
        private static PostMappingBackfillResult empty(long cursor) {
            return new PostMappingBackfillResult(0, 0, 0, 0, cursor, true);
        }
    }
}
