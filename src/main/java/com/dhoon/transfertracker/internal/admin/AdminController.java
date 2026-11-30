package com.dhoon.transfertracker.internal.admin;

import com.dhoon.transfertracker.internal.post.sync.service.PostMappingBackfillService;
import com.dhoon.transfertracker.internal.post.sync.service.PostSaveOrchestrationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Slf4j
@RequiredArgsConstructor
public class AdminController {

    private final PostSaveOrchestrationService orchService;
    private final PostMappingBackfillService postMappingBackfillService;

    private final com.dhoon.transfertracker.internal.post.sync.service.PostNewsAnalysisOrchestrationService newsAnalysis;

    @PostMapping("/api/admin/posts/news-analysis/enrich-players")
    public ResponseEntity<com.dhoon.transfertracker.internal.post.sync.service.PostNewsAnalysisOrchestrationService.Result> enrichNewsPlayers(
            @RequestParam(required = false) Long afterPostId,
            @RequestParam(required = false) Integer batchSize) {
        return ResponseEntity.ok(newsAnalysis.enrichMissingPlayers(afterPostId, batchSize));
    }

    @PostMapping("/api/admin/posts/news-analysis/reconcile-links")
    public ResponseEntity<com.dhoon.transfertracker.internal.post.sync.service.PostNewsAnalysisOrchestrationService.Result> reconcileNewsLinks(
            @RequestParam(required = false) Long afterPostId,
            @RequestParam(required = false) Integer batchSize) {
        return ResponseEntity.ok(newsAnalysis.reconcileLinks(afterPostId, batchSize));
    }

    @PostMapping("/api/admin/posts/news-analysis/backfill")
    public ResponseEntity<com.dhoon.transfertracker.internal.post.sync.service.PostNewsAnalysisOrchestrationService.Result> backfillNewsAnalysis(
            @RequestParam(required = false) Long afterPostId,
            @RequestParam(required = false) Integer batchSize,
            @RequestParam(defaultValue = "false") boolean refresh) {
        return ResponseEntity.ok(newsAnalysis.backfill(afterPostId, batchSize, refresh));
    }

    @PostMapping("/api/admin/posts/{postId}/retry")
    public ResponseEntity<Void> retryPost(@PathVariable Long postId) {
        orchService.retryPost(postId);

        return ResponseEntity.ok().build();
    }

    @PostMapping("/api/admin/posts/transfer-previews/backfill")
    public ResponseEntity<PostMappingBackfillService.TransferPreviewBackfillResult> backfillTransferPreviews(
            @RequestParam(required = false) Long afterPostId,
            @RequestParam(required = false) Integer batchSize) {
        return ResponseEntity.ok(postMappingBackfillService.backfillTransferPreviews(afterPostId, batchSize));
    }

    @PostMapping("/api/admin/posts/mappings/backfill")
    public ResponseEntity<PostMappingBackfillService.PostMappingBackfillResult> backfillPostMappings(
            @RequestParam(required = false) Long afterPostId,
            @RequestParam(required = false) Integer batchSize
    ) {
        return ResponseEntity.ok(postMappingBackfillService.backfill(afterPostId, batchSize));
    }
}
