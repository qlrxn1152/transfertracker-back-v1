package com.dhoon.transfertracker.internal.post.sync.service;

import com.dhoon.transfertracker.external.openai.dto.response.TranslationResult;
import com.dhoon.transfertracker.internal.player.domain.Player;
import com.dhoon.transfertracker.internal.player.repository.PlayerRepository;
import com.dhoon.transfertracker.internal.post.domain.*;
import com.dhoon.transfertracker.internal.post.exception.NotFoundPostException;
import com.dhoon.transfertracker.internal.post.record.PostGenerationResult;
import com.dhoon.transfertracker.internal.post.record.TeamAssignPostResult;
import com.dhoon.transfertracker.internal.post.repository.PostPlayerRepository;
import com.dhoon.transfertracker.internal.post.repository.PostRepository;
import com.dhoon.transfertracker.internal.post.repository.PostSyncStatusRepository;
import com.dhoon.transfertracker.internal.post.repository.PostTeamRepository;
import com.dhoon.transfertracker.internal.team.repository.TeamRepository;
import com.dhoon.transfertracker.internal.team.domain.Team;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

@Service
@Slf4j
@Transactional
@RequiredArgsConstructor
public class PostSaveTxService {

    private final PostRepository postRepository;
    private final PostSyncStatusRepository postSyncStatusRepository;

    private final TeamRepository teamRepository;
    private final PlayerRepository playerRepository;

    private final PostTeamRepository postTeamRepository;
    private final PostPlayerRepository postPlayerRepository;


    public Post savePost(PostGenerationResult generatedPost, PostJournalist journalist) {

        String generationContent = generatedPost.generationContent();
        String externalPostId = generatedPost.externalPostId();
        Boolean transferRelated = generatedPost.transferRelated();

        Post savedPost = postRepository.findByExternalPostId(externalPostId)
                .orElseGet(() -> postRepository.save(Post.createPost(
                                journalist,
                                generationContent,
                                externalPostId,
                                transferRelated
                        ))
                );

        postSyncStatusRepository.findByPostId(savedPost.getId())
                .orElseGet(() -> postSyncStatusRepository.save(PostSyncStatus.createPostSyncStatus(savedPost)));

        return savedPost;
    }

    /**
     * Applies only team/player relationships for legacy posts. It deliberately
     * does not mutate PostSyncStatus, translate content, or send notifications.
     */
    public PostMappingAssignmentCount assignTeamPlayerForBackfill(TeamAssignPostResult assignResult) {
        Post post = postRepository.findById(assignResult.postId())
                .orElseThrow(NotFoundPostException::new);
        return assignMappings(post, assignResult);
    }

    private PostMappingAssignmentCount assignMappings(Post post, TeamAssignPostResult assignResult) {
        int createdTeamMappings = assignResult.teamNames().stream()
                .filter(teamName -> teamName != null && !teamName.isBlank())
                .map(String::trim)
                .distinct()
                .map(name -> resolveTeam(name, post.getId()))
                .flatMap(java.util.Optional::stream)
                .distinct()
                .mapToInt(team -> postTeamRepository.findByTeamIdAndPostId(team.getId(), post.getId())
                        .map(ignored -> 0)
                        .orElseGet(() -> {
                            postTeamRepository.save(PostTeam.postAssignTeam(team, post));
                            return 1;
                        }))
                .sum();

        int createdPlayerMappings = assignResult.playerNames().stream()
                .filter(playerName -> playerName != null && !playerName.isBlank())
                .map(String::trim)
                .distinct()
                .map(name -> resolvePlayer(name, originFor(name, assignResult), post.getId(), post.getContentCreatedAt().toLocalDate()))
                .flatMap(java.util.Optional::stream)
                .mapToInt(player -> postPlayerRepository.findByPlayerIdAndPostId(player.getId(), post.getId())
                        .map(ignored -> 0)
                        .orElseGet(() -> {
                            postPlayerRepository.save(PostPlayer.postAssignPlayer(player, post));
                            return 1;
                        }))
                .sum();

        return new PostMappingAssignmentCount(createdTeamMappings, createdPlayerMappings);
    }

    private java.util.Optional<Team> resolveTeam(String teamName, Long postId) {
        java.util.List<Team> matches = TeamNameResolver.candidates(teamRepository, teamName);
        if (matches.size() != 1) {
            log.warn("entity_mapping_failure type=TEAM postId={} reason={} name={} candidateCount={}", postId, matches.isEmpty() ? "NOT_FOUND" : "AMBIGUOUS", teamName, matches.size());
            recordResolution(postId, "TEAM", teamName, matches.isEmpty() ? "NOT_FOUND" : "AMBIGUOUS", matches.size());
            return java.util.Optional.empty();
        }
        recordResolution(postId, "TEAM", teamName, null, 1);
        return java.util.Optional.of(matches.getFirst());
    }

    private Optional<Player> resolvePlayer(String playerName, Long originId, Long postId, java.time.LocalDate asOf) {
        var match = PlayerNameResolver.resolve(playerRepository, playerName, originId, postId, asOf);
        recordResolution(postId, "PLAYER", playerName, match.reason(), match.candidateCount());
        return match.player();
    }

    private void recordResolution(Long postId, String type, String name, String reason, int count) {
        String key = com.dhoon.transfertracker.internal.mapping.EntityNameNormalizer.normalize(name);
        if (key.isBlank() || key.length() > 255 || name.length() > 255) return;
        if (reason == null) {
            postRepository.markMappingResolved(postId, type, key);
        } else {
            postRepository.recordMappingFailure(postId, type, key, name, reason, count);
        }
    }

    private Long originFor(String name, TeamAssignPostResult result) {
        var context = result.transferContext();
        if (context == null || context.playerName() == null || !name.equals(context.playerName().trim())
                || context.fromTeamName() == null || !result.teamNames().contains(context.fromTeamName())) return null;
        return resolveTeam(context.fromTeamName().trim(), result.postId()).map(Team::getId).orElse(null);
    }

    @Transactional(readOnly = true)
    public com.dhoon.transfertracker.internal.post.record.TransferCandidateReview.Request preparePlayerReview(
            TeamAssignPostResult result, String article) {
        var post = postRepository.findById(result.postId()).orElse(null);
        var context = result.transferContext();
        if (post == null || !post.isTransferRelated() || !Objects.equals(post.getContent(), article)
                || context == null || context.playerName() == null || context.playerName().isBlank()) return null;
        String name = context.playerName().strip();
        Long origin = reviewOrigin(result);
        var date = post.getContentCreatedAt().toLocalDate();
        if (PlayerNameResolver.resolve(playerRepository, name, origin, post.getId(), date).player().isPresent()) return null;
        var candidates = new java.util.LinkedHashMap<Long, Player>();
        var key = com.dhoon.transfertracker.internal.mapping.EntityNameNormalizer.normalize(name);
        var abbreviation = PlayerNameResolver.abbreviate(name);
        var found = new java.util.ArrayList<>(playerRepository.findAllByAnyDisplayName(name));
        found.addAll(playerRepository.findAllByAliasKey(key));
        if (abbreviation != null) {
            found.addAll(playerRepository.findAllByAnyDisplayName(abbreviation));
            found.addAll(playerRepository.findAllByAliasKey(com.dhoon.transfertracker.internal.mapping.EntityNameNormalizer.normalize(abbreviation)));
        }
        if (found.isEmpty() && key.length() >= 4) {
            found.addAll(playerRepository.findReviewPrefix(key, PageRequest.of(0, 26)));
            String[] words = name.split("\\s+");
            if (words.length > 1 && words[words.length - 1].length() >= 4) {
                found.addAll(playerRepository.findByPlayerNameContainingIgnoreCase(words[words.length - 1], PageRequest.of(0, 26)).getContent());
            }
        }
        found.forEach(p -> candidates.putIfAbsent(p.getId(), p));
        if (candidates.isEmpty() || candidates.size() > 25) return null;
        var ids = new java.util.ArrayList<>(candidates.keySet());
        var clubIds = new java.util.HashSet<Long>();
        if (origin != null) {
            playerRepository.findCandidatesOnTeam(origin, ids).forEach(p -> clubIds.add(p.getId()));
            playerRepository.findCandidatesOnHistoricalTeam(origin, ids, date).forEach(p -> clubIds.add(p.getId()));
        }
        var entries = candidates.values().stream().map(p ->
                new com.dhoon.transfertracker.internal.post.record.TransferCandidateReview.Candidate(
                        p.getId(), p.getPlayerName(), playerRepository.findReviewAliases(p.getId(), PageRequest.of(0, 20)),
                        clubIds.contains(p.getId()))).toList();
        return new com.dhoon.transfertracker.internal.post.record.TransferCandidateReview.Request(
                post.getId(), article, "PLAYER", name, entries);
    }

    @Transactional(readOnly = true)
    public boolean verifyPlayerReview(TeamAssignPostResult result,
            com.dhoon.transfertracker.internal.post.record.TransferCandidateReview.Decision decision) {
        var post = postRepository.findById(result.postId()).orElse(null);
        if (post == null || decision == null || decision.canonicalName() == null) return false;
        if (post.getTransferPlayerId() != null && !Objects.equals(post.getTransferPlayerId(), decision.selectedId())) return false;
        return PlayerNameResolver.resolve(playerRepository, decision.canonicalName(), reviewOrigin(result),
                post.getId(), post.getContentCreatedAt().toLocalDate()).player()
                .map(p -> Objects.equals(p.getId(), decision.selectedId())).orElse(false);
    }

    @Transactional(readOnly = true)
    public com.dhoon.transfertracker.internal.post.record.TransferCandidateReview.Request prepareTeamReview(
            TeamAssignPostResult result, String article, String name) {
        var post = postRepository.findById(result.postId()).orElse(null);
        if (post == null || !post.isTransferRelated() || !Objects.equals(post.getContent(), article)
                || name == null || name.isBlank() || !result.teamNames().contains(name)) return null;
        var exact = TeamNameResolver.candidates(teamRepository, name);
        if (exact.size() == 1) return null;
        var candidates = new java.util.LinkedHashMap<Long, Team>();
        exact.forEach(t -> candidates.putIfAbsent(t.getId(), t));
        if (candidates.isEmpty()) {
            var key = com.dhoon.transfertracker.internal.mapping.EntityNameNormalizer.normalize(name);
            if (key.length() < 3) return null;
            teamRepository.findReviewPrefix(key, PageRequest.of(0, 26))
                    .forEach(t -> candidates.putIfAbsent(t.getId(), t));
            teamRepository.findByTeamNameContainingIgnoreCase(name, PageRequest.of(0, 26))
                    .forEach(t -> candidates.putIfAbsent(t.getId(), t));
        }
        if (candidates.isEmpty() || candidates.size() > 25) return null;
        var entries = candidates.values().stream().map(t ->
                new com.dhoon.transfertracker.internal.post.record.TransferCandidateReview.Candidate(
                        t.getId(), t.getTeamName(), teamRepository.findReviewAliases(t.getId(), PageRequest.of(0, 20)),
                        false)).toList();
        return new com.dhoon.transfertracker.internal.post.record.TransferCandidateReview.Request(
                post.getId(), article, "TEAM", name, entries);
    }

    @Transactional(readOnly = true)
    public boolean verifyTeamReview(TeamAssignPostResult result, String originalName,
            com.dhoon.transfertracker.internal.post.record.TransferCandidateReview.Decision decision) {
        var post = postRepository.findById(result.postId()).orElse(null);
        if (post == null || decision == null || decision.canonicalName() == null || result.transferContext() == null) return false;
        var context = result.transferContext();
        if (Objects.equals(originalName, context.fromTeamName()) && post.getTransferFromTeamId() != null
                && !Objects.equals(post.getTransferFromTeamId(), decision.selectedId())) return false;
        if (Objects.equals(originalName, context.toTeamName()) && post.getTransferToTeamId() != null
                && !Objects.equals(post.getTransferToTeamId(), decision.selectedId())) return false;
        var candidates = TeamNameResolver.candidates(teamRepository, decision.canonicalName());
        return candidates.size() == 1 && Objects.equals(candidates.getFirst().getId(), decision.selectedId());
    }

    private Long reviewOrigin(TeamAssignPostResult result) {
        var context = result.transferContext();
        if (context == null || context.fromTeamName() == null || !result.teamNames().contains(context.fromTeamName())) return null;
        var teams = TeamNameResolver.candidates(teamRepository, context.fromTeamName());
        return teams.size() == 1 ? teams.getFirst().getId() : null;
    }

    public boolean checkExistPost(String externalPostId) {
        return postRepository.existsByExternalPostId(externalPostId);
    }

    public enum ClaimMode { NEW, RECOVERY, MANUAL }

    // The step + retry count identifies a processing attempt. A stale worker
    // cannot commit changes after a recovery worker has claimed a new attempt.
    public record StepClaim(Long postId, String content, PostSyncStep step, int attempt) { }

    public Optional<StepClaim> claimStep(Long postId, PostSyncStep step, ClaimMode mode,
                                         LocalDateTime retryBefore, LocalDateTime staleBefore,
                                         int maxRetries) {
        PostSyncStatus status = postSyncStatusRepository.findLockedByPostId(postId).orElse(null);
        if (status == null || status.getCurrentStep() != step
                || status.getCurrentStepStatus() == PostSyncStatusType.COMPLETED) {
            return Optional.empty();
        }

        if (status.getCurrentStepStatus() == PostSyncStatusType.PROCESSING) {
            if (mode != ClaimMode.RECOVERY || !status.getUpdatedAt().isBefore(staleBefore)) {
                return Optional.empty();
            }
            status.fail(step == PostSyncStep.NOTIFICATION
                    ? "Stale notification: delivery uncertain; manual review required"
                    : "Stale processing attempt");
            if (step == PostSyncStep.NOTIFICATION || status.getRetryCount() >= maxRetries) {
                log.warn("게시물 자동 복구 중단. postId={}, step={}, attempts={}", postId, step, status.getRetryCount());
                return Optional.empty();
            }
            status.retry();
        } else if (status.getCurrentStepStatus() == PostSyncStatusType.FAILED) {
            // FCM has no exactly-once guarantee; partial sends cannot be safely replayed.
            if (step == PostSyncStep.NOTIFICATION || mode == ClaimMode.NEW
                    || (mode == ClaimMode.RECOVERY && (status.getRetryCount() >= maxRetries
                    || !status.getUpdatedAt().isBefore(retryBefore)
                    || PostContentPolicy.NON_NEWS_ERROR.equals(status.getErrorMessage())))) {
                return Optional.empty();
            }
            status.retry();
        } else {
            if (mode == ClaimMode.MANUAL) {
                return Optional.empty();
            }
            status.start();
        }

        String content = status.getPost().getContent();
        if (PostContentPolicy.isNonNews(content)) {
            status.fail(PostContentPolicy.NON_NEWS_ERROR);
            log.warn("축구 소식이 아닌 게시물은 후속 처리하지 않습니다. postId={}", postId);
            return Optional.empty();
        }
        return Optional.of(new StepClaim(postId, content, step, status.getRetryCount()));
    }

    @Transactional(readOnly = true)
    public List<Long> getRecoveryIds(PostSyncStep step, LocalDateTime retryBefore,
                                      LocalDateTime staleBefore, int maxRetries, int limit) {
        return postSyncStatusRepository.findRecoveryIds(step, PostSyncStatusType.PENDING,
                PostSyncStatusType.FAILED, PostSyncStatusType.PROCESSING,
                maxRetries, retryBefore, staleBefore, step != PostSyncStep.NOTIFICATION,
                PageRequest.of(0, limit));
    }

    public void completeAssignment(StepClaim claim, TeamAssignPostResult result) {
        if (claim.step() != PostSyncStep.ASSIGN || !Objects.equals(claim.postId(), result.postId())
                || result.teamNames() == null || result.playerNames() == null) {
            throw new IllegalArgumentException("Invalid assignment result");
        }
        PostSyncStatus status = requireActiveClaim(claim);
        assignMappings(status.getPost(), result);
        assignTransferPreview(status.getPost(), result);
        status.complete();
    }

    private boolean assignTransferPreview(Post post, TeamAssignPostResult result) {
        var context = result.transferContext();
        if (!post.isTransferRelated() || context == null || context.playerName() == null
                || context.playerName().isBlank() || !result.playerNames().contains(context.playerName())) {
            if (post.isTransferRelated()) log.info("transfer_preview_skip postId={} reason=NO_VALID_SUBJECT_CONTEXT", post.getId());
            return false;
        }

        String playerName = safeContextName(context.playerName(), result.playerNames());
        if (playerName == null) return false;
        var player = resolvePlayer(playerName, originFor(playerName, result), post.getId(), post.getContentCreatedAt().toLocalDate());
        Long playerId = player.filter(p -> postPlayerRepository.findByPlayerIdAndPostId(p.getId(), post.getId()).isPresent())
                .map(Player::getId).orElse(null);
        String fromName = safeContextName(context.fromTeamName(), result.teamNames());
        String toName = safeContextName(context.toTeamName(), result.teamNames());
        Long fromId = resolveTransferTeam(post.getId(), fromName, result.teamNames());
        Long toId = resolveTransferTeam(post.getId(), toName, result.teamNames());
        String stage = context.stage();
        if (stage != null && !java.util.Set.of("INTEREST", "NEGOTIATING", "BID_SUBMITTED",
                "AGREEMENT", "HERE_WE_GO", "OFFICIAL", "CONTRACT_EXTENSION").contains(stage)) stage = null;
        // Never merge partial roles across different subjects or conflicting prior evidence.
        if (conflicts(post.getTransferPlayerId(), playerId)
                || conflicts(post.getTransferFromTeamId(), fromId)
                || conflicts(post.getTransferToTeamId(), toId)
                || conflicts(post.getTransferStage(), stage)
                || !compatibleName(post.getTransferPlayerName(), playerName, post.getTransferPlayerId(), playerId)
                || !compatibleName(post.getTransferFromTeamName(), fromName, post.getTransferFromTeamId(), fromId)
                || !compatibleName(post.getTransferToTeamName(), toName, post.getTransferToTeamId(), toId)) return false;
        if (post.getTransferPlayerId() != null && playerId == null) return false;
        if (post.getTransferPlayerId() == null && post.getTransferPlayerName() != null
                && !sameName(post.getTransferPlayerName(), playerName)) return false;
        playerId = keep(post.getTransferPlayerId(), playerId);
        fromId = keep(post.getTransferFromTeamId(), fromId);
        toId = keep(post.getTransferToTeamId(), toId);
        stage = keep(post.getTransferStage(), stage);
        playerName = keep(post.getTransferPlayerName(), playerName);
        fromName = keep(post.getTransferFromTeamName(), fromName);
        toName = keep(post.getTransferToTeamName(), toName);
        if ("CONTRACT_EXTENSION".equals(stage)) {
            if (post.getTransferFromTeamId() != null || post.getTransferToTeamId() != null
                    || post.getTransferFromTeamName() != null || post.getTransferToTeamName() != null) return false;
            fromId = null; toId = null; fromName = null; toName = null;
        } else if ((fromId != null && fromId.equals(toId)) || sameName(fromName, toName)) return false;
        if (Objects.equals(playerId, post.getTransferPlayerId())
                && Objects.equals(fromId, post.getTransferFromTeamId())
                && Objects.equals(toId, post.getTransferToTeamId())
                && Objects.equals(stage, post.getTransferStage())
                && Objects.equals(playerName, post.getTransferPlayerName())
                && Objects.equals(fromName, post.getTransferFromTeamName())
                && Objects.equals(toName, post.getTransferToTeamName())) return false;
        post.assignTransferPreview(playerId, fromId, toId, stage, playerName, fromName, toName);
        log.info("transfer_preview_saved postId={} playerId={} fromTeamId={} toTeamId={} stage={}",
                post.getId(), playerId, fromId, toId, stage);
        return true;
    }

    private static String safeContextName(String name, List<String> names) {
        return name == null || name.isBlank() || name.length() > 255 || !names.contains(name) ? null : name.strip();
    }
    private static <T> T keep(T existing, T incoming) { return existing == null ? incoming : existing; }
    private static boolean conflicts(Object existing, Object incoming) {
        return existing != null && incoming != null && !existing.equals(incoming);
    }
    private static boolean sameName(String a, String b) {
        return a != null && b != null && com.dhoon.transfertracker.internal.mapping.EntityNameNormalizer.normalize(a)
                .equals(com.dhoon.transfertracker.internal.mapping.EntityNameNormalizer.normalize(b));
    }
    private static boolean compatibleName(String oldName, String newName, Long oldId, Long newId) {
        return oldName == null || newName == null || sameName(oldName, newName)
                || (oldId != null && oldId.equals(newId));
    }

    private Long resolveTransferTeam(Long postId, String name, List<String> assignedNames) {
        if (name == null || name.isBlank() || !assignedNames.contains(name)) return null;
        return resolveTeam(name.trim(), postId).map(Team::getId)
                .filter(id -> postTeamRepository.findByTeamIdAndPostId(id, postId).isPresent()).orElse(null);
    }

    // Historical enrichment must not restart processing or send notifications.
    public boolean assignTransferPreviewForBackfill(TeamAssignPostResult result) {
        var status = postSyncStatusRepository.findLockedByPostId(result.postId());
        if (status.isPresent() && status.get().getCurrentStepStatus() != PostSyncStatusType.COMPLETED) return false;
        Post post = postRepository.findLockedById(result.postId()).orElse(null);
        if (post == null || !post.isTransferRelated() || (post.getTransferPlayerId() != null
                    && ("CONTRACT_EXTENSION".equals(post.getTransferStage())
                        || (post.getTransferFromTeamId() != null && post.getTransferToTeamId() != null && post.getTransferStage() != null)))
                || PostContentPolicy.isNonNews(post.getContent())) return false;
        assignMappings(post, result);
        return assignTransferPreview(post, result);
    }

    public void completeTranslation(StepClaim claim, TranslationResult result) {
        if (claim.step() != PostSyncStep.TRANSLATE || !Objects.equals(claim.postId(), result.getPostId())
                || result.getTranslatedContent() == null || result.getTranslatedContent().isBlank()) {
            throw new IllegalArgumentException("Invalid translation result");
        }
        PostSyncStatus status = requireActiveClaim(claim);
        status.getPost().translate(result.getTranslatedContent());
        status.complete();
    }

    public void completeNotification(StepClaim claim) {
        if (claim.step() != PostSyncStep.NOTIFICATION) {
            throw new IllegalArgumentException("Invalid notification claim");
        }
        requireActiveClaim(claim).complete();
    }

    public boolean failClaim(StepClaim claim, String errorMessage) {
        PostSyncStatus status = postSyncStatusRepository.findLockedByPostId(claim.postId()).orElse(null);
        if (!matchesClaim(status, claim)) {
            return false;
        }
        String message = errorMessage == null ? "Unknown processing failure" : errorMessage;
        int length = Math.min(message.codePointCount(0, message.length()), 255);
        status.fail(message.substring(0, message.offsetByCodePoints(0, length)));
        return true;
    }

    private PostSyncStatus requireActiveClaim(StepClaim claim) {
        PostSyncStatus status = postSyncStatusRepository.findLockedByPostId(claim.postId()).orElse(null);
        if (!matchesClaim(status, claim)) {
            throw new IllegalStateException("Post processing claim is no longer active");
        }
        return status;
    }

    private boolean matchesClaim(PostSyncStatus status, StepClaim claim) {
        return status != null && status.getCurrentStep() == claim.step()
                && status.getCurrentStepStatus() == PostSyncStatusType.PROCESSING
                && status.getRetryCount() == claim.attempt();
    }

    @Transactional(readOnly = true)
    public PostRetryData getPostRetryData(Long postId) {
        PostSyncStatus postSyncStatus = postSyncStatusRepository.findByPostId(postId).orElseThrow();

        Post post = postSyncStatus.getPost();

        return new PostRetryData(
                postId,
                post.getContent(),
                postSyncStatus.getCurrentStep()
        );
    }

    public record PostRetryData(Long postId, String content, PostSyncStep step) { }

    public record PostMappingAssignmentCount(int createdTeamMappings, int createdPlayerMappings) { }
}
