package com.dhoon.transfertracker.internal.post.sync.controller;

import com.dhoon.transfertracker.internal.post.sync.service.PostSyncOrchestrationService;
import com.dhoon.transfertracker.internal.post.domain.PostJournalist;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@Slf4j
@RequiredArgsConstructor
@RequestMapping("/api/admin/sync/post")
public class PostSyncController {

    private final PostSyncOrchestrationService orchestrationService;

    @PostMapping("/{journalist}")
    public ResponseEntity<Void> syncPosts(@PathVariable PostJournalist journalist) {
        orchestrationService.syncPost(journalist);

        return ResponseEntity.noContent().build();
    }
}
