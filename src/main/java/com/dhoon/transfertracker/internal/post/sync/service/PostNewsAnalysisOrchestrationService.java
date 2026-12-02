package com.dhoon.transfertracker.internal.post.sync.service;
import com.dhoon.transfertracker.external.football.dto.response.ApiFootballPlayerTransfersResponse;
import com.dhoon.transfertracker.external.openai.client.OpenAiClient;
import com.dhoon.transfertracker.internal.post.domain.PostSyncStatusType;
import com.dhoon.transfertracker.internal.post.repository.PostRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

@Service
@Slf4j
@RequiredArgsConstructor
public class PostNewsAnalysisOrchestrationService {
    private final PostRepository posts;
    private final PostNewsContextService writer;
    private final OpenAiClient ai;
    @org.springframework.beans.factory.annotation.Autowired
    private ExternalContextPlayerResolver externalPlayers;

    private int enrichPlayers(Long id, java.util.Map<String, java.util.List<tools.jackson.databind.JsonNode>> searches,
            java.util.Map<Long, ApiFootballPlayerTransfersResponse.ResponseItem> histories) {
        if (externalPlayers == null) return 0;
        int count = 0;
        for (var target : writer.missingPlayers(id)) {
            try {
                var match = externalPlayers.resolve(target.name(), target.originApiId(), target.asOf(), searches, histories);
                if (match.isPresent() && writer.attachVerifiedPlayer(target, match.get())) count++;
            } catch (RuntimeException ex) {
                log.warn("external_player_enrichment_failed postId={} contextId={} error={}",
                        id, target.contextId(), ex.getClass().getSimpleName());
            }
        }
        return count;
    }

    public Result enrichMissingPlayers(Long afterPostId, Integer batchSize) {
        long cursor = afterPostId == null ? 0 : Math.max(0, afterPostId);
        int size = batchSize == null ? 10 : Math.clamp(batchSize, 1, 25);
        var ids = posts.findMissingContextPlayerTargets(cursor, PostSyncStatusType.COMPLETED, PageRequest.of(0, size + 1));
        boolean completed = ids.size() <= size;
        var targets = completed ? ids : ids.subList(0, size);
        var searches = new java.util.HashMap<String, java.util.List<tools.jackson.databind.JsonNode>>();
        var histories = new java.util.HashMap<Long, ApiFootballPlayerTransfersResponse.ResponseItem>();
        int count = 0;
        for (Long id : targets) if (enrichPlayers(id, searches, histories) > 0) count++;
        return new Result(targets.size(), count, targets.isEmpty() ? cursor : targets.getLast(), completed);
    }

    public boolean analyze(Long id, String article) {
        return analyze(id, article, false);
    }

    public boolean analyze(Long id, String article, boolean refresh) {
        com.dhoon.transfertracker.internal.post.record.PostNewsAnalysis result;
        try { result = ai.analyzeNews(id, article); }
        catch (RuntimeException e) {
            log.warn("news_analysis_api_failed postId={} error={}", id, e.getClass().getSimpleName());
            result = null;
        }
        boolean stored = refresh ? writer.store(id, article, result, true) : writer.store(id, article, result);
        if (stored) enrichPlayers(id, new java.util.HashMap<>(), new java.util.HashMap<>());
        return stored;
    }

    public Result reconcileLinks(Long afterPostId, Integer batchSize) {
        long cursor = afterPostId == null ? 0 : Math.max(0, afterPostId);
        int size = batchSize == null ? 100 : Math.clamp(batchSize, 1, 500);
        var ids = posts.findContextLinkTargets(cursor, PostSyncStatusType.COMPLETED, PageRequest.of(0, size + 1));
        boolean completed = ids.size() <= size;
        var targets = completed ? ids : ids.subList(0, size);
        int count = 0;
        for (Long id : targets) if (writer.reconcileLinks(id)) count++;
        return new Result(targets.size(), count, targets.isEmpty() ? cursor : targets.getLast(), completed);
    }

    public record Result(int targetedPosts, int analyzedPosts, long nextAfterPostId, boolean completed) {}
    public Result backfill(Long afterPostId, Integer batchSize) {
        return backfill(afterPostId, batchSize, false);
    }

    public Result backfill(Long afterPostId, Integer batchSize, boolean refresh) {
        long cursor = afterPostId == null ? 0 : Math.max(0, afterPostId);
        int size = batchSize == null ? 10 : Math.clamp(batchSize, 1, 25);
        var rows = refresh ? posts.findNewsRefreshTargets(cursor, PostSyncStatusType.COMPLETED, PageRequest.of(0, size + 1))
                : posts.findNewsAnalysisTargets(cursor, PostSyncStatusType.COMPLETED, PageRequest.of(0, size + 1));
        boolean completed = rows.size() <= size;
        var targets = completed ? rows : rows.subList(0, size);
        int count = 0;
        for (var post : targets) if (analyze(post.getId(), post.getContent(), refresh)) count++;
        return new Result(targets.size(), count, targets.isEmpty() ? cursor : targets.getLast().getId(), completed);
    }
}
