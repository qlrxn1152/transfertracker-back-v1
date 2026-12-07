package com.dhoon.transfertracker.internal.post.classification.service;

import com.dhoon.transfertracker.external.openai.client.OpenAiClient;
import com.dhoon.transfertracker.external.openai.dto.request.PostClassificationRequest;
import com.dhoon.transfertracker.external.openai.dto.response.PostClassificationResponse;
import com.dhoon.transfertracker.internal.post.classification.dto.ClassifiedPost;
import com.dhoon.transfertracker.internal.post.domain.ClassificationStatus;
import com.dhoon.transfertracker.internal.post.domain.Post;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

@Service
@Slf4j
@RequiredArgsConstructor
public class PostClassificationOrchestrationService {

    private final PostClassificationTxService txService;
    private final PostClassificationService classificationService;
    private final OpenAiClient openAiClient;

    public void classifyPost(Long postId) {
        Post post = txService.findPost(postId);

        if (post.getClassificationStatus() == ClassificationStatus.COMPLETED) {
            return;
        }

        try {
            PostClassificationRequest request = new PostClassificationRequest(post.getId(), post.getContent());
            PostClassificationResponse response = openAiClient.classifyPost(request);

            ClassifiedPost classifiedPost = classificationService.classify(response);

            txService.saveClassification(classifiedPost);

            log.debug("게시물 분류 처리 완료 postId={}", postId);


        } catch (RuntimeException e) {
            log.error("게시물 분류 처리 실패 postId={}", postId, e);

            try {
                txService.failClassification(postId);
            } catch (RuntimeException failureException) {
                e.addSuppressed(failureException);
            }

            throw e;
        }



    }





}
