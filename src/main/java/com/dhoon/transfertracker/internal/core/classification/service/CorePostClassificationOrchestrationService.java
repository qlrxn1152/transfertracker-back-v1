package com.dhoon.transfertracker.internal.core.classification.service;

import com.dhoon.transfertracker.external.openai.client.OpenAiClient;
import com.dhoon.transfertracker.external.openai.dto.request.CorePostClassificationRequest;
import com.dhoon.transfertracker.external.openai.dto.response.CorePostClassificationResponse;
import com.dhoon.transfertracker.internal.core.classification.dto.ClassifiedCorePost;
import com.dhoon.transfertracker.internal.core.domain.ClassificationStatus;
import com.dhoon.transfertracker.internal.core.domain.CorePost;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

@Service
@Slf4j
@RequiredArgsConstructor
public class CorePostClassificationOrchestrationService {

    private final CorePostClassificationTxService txService;
    private final CorePostClassificationService classificationService;
    private final OpenAiClient openAiClient;

    public void classifyPost(Long postId) {
        CorePost corePost = txService.findCorePost(postId);

        if (corePost.getClassificationStatus() == ClassificationStatus.COMPLETED) {
            return;
        }

        try {
            CorePostClassificationRequest request = new CorePostClassificationRequest(corePost.getId(), corePost.getContent());
            CorePostClassificationResponse response = openAiClient.classifyCorePost(request);

            ClassifiedCorePost classifiedPost = classificationService.classify(response);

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
