package com.dhoon.transfertracker.internal.core.sync.service;

import com.dhoon.transfertracker.external.openai.dto.response.CorePostGenerationResponse;
import com.dhoon.transfertracker.internal.core.classification.event.CorePostClassificationEvent;
import com.dhoon.transfertracker.internal.core.classification.producer.CorePostClassificationProducer;
import com.dhoon.transfertracker.internal.core.sync.dto.response.CollectedPost;
import com.dhoon.transfertracker.internal.core.sync.dto.response.GeneratedCorePost;
import com.dhoon.transfertracker.internal.post.domain.PostJournalist;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@Slf4j
@RequiredArgsConstructor
public class CorePostSyncOrchestrationService {

    private final CorePostSyncTxService corePostSyncTxService;
    private final CorePostCollectionService collectionService;
    private final CorePostGenerationService generationService;

    private final CorePostClassificationProducer corePostClassificationProducer;

    public void syncPost(PostJournalist journalist) {
        List<CollectedPost> collectedPosts = collectionService.collectPosts(journalist);
        if (collectedPosts.isEmpty()) {
            return;
        }

        List<GeneratedCorePost> generatedCorePost = generationService.generationPosts(collectedPosts);
        if (generatedCorePost.isEmpty()) {
            return;
        }

        List<Long> savedPostIds = corePostSyncTxService.syncPost(generatedCorePost);

        savedPostIds.forEach(postId -> {
            try {
                corePostClassificationProducer.publish(new CorePostClassificationEvent(postId));
            } catch (RuntimeException e) {
                log.error("게시물 분류 이벤트 발행 요청 실패 postId={}", postId, e);
            }
        });

    }

}
