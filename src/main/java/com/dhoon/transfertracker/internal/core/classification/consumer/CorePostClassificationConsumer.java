package com.dhoon.transfertracker.internal.core.classification.consumer;

import com.dhoon.transfertracker.internal.core.classification.event.CorePostClassificationEvent;
import com.dhoon.transfertracker.internal.core.classification.service.CorePostClassificationOrchestrationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

@Component
@Slf4j
@RequiredArgsConstructor
public class CorePostClassificationConsumer {

    private final ObjectMapper objectMapper;
    private final CorePostClassificationOrchestrationService orchestrationService;

    @KafkaListener(
            topics = "core-post.classification.v1",
            groupId = "core-post-classification-group"
    )
    public void consume(String message) {
        CorePostClassificationEvent event = objectMapper.readValue(message, CorePostClassificationEvent.class);

        log.debug("게시물 분류 이벤트 수신 postId={}", event.postId());

        orchestrationService.classifyPost(event.postId());

    }
}
