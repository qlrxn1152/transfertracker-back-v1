package com.dhoon.transfertracker.internal.post.sync.service;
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
        return refresh ? writer.store(id, article, result, true) : writer.store(id, article, result);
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
