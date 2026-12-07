package com.dhoon.transfertracker.internal.post.sync.service;

import com.dhoon.transfertracker.internal.post.classification.event.PostClassificationEvent;
import com.dhoon.transfertracker.internal.post.classification.producer.PostClassificationProducer;
import com.dhoon.transfertracker.internal.post.sync.dto.response.CollectedPost;
import com.dhoon.transfertracker.internal.post.sync.dto.response.GeneratedPost;
import com.dhoon.transfertracker.internal.post.domain.PostJournalist;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@Slf4j
@RequiredArgsConstructor
public class PostSyncOrchestrationService {

    private final PostSyncTxService postSyncTxService;
    private final PostCollectionService collectionService;
    private final PostGenerationService generationService;

    private final PostClassificationProducer postClassificationProducer;

    public void syncPost(PostJournalist journalist) {
        List<CollectedPost> collectedPosts = collectionService.collectPosts(journalist);
        if (collectedPosts.isEmpty()) {
            return;
        }

        List<GeneratedPost> generatedPost = generationService.generationPosts(collectedPosts);
        if (generatedPost.isEmpty()) {
            return;
        }

        List<Long> savedPostIds = postSyncTxService.syncPost(generatedPost);

        savedPostIds.forEach(postId -> {
            try {
                postClassificationProducer.publish(new PostClassificationEvent(postId));
            } catch (RuntimeException e) {
                log.error("게시물 분류 이벤트 발행 요청 실패 postId={}", postId, e);
            }
        });

    }

}
