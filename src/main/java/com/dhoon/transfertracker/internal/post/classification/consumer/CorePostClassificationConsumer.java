package com.dhoon.transfertracker.internal.post.classification.consumer;

import com.dhoon.transfertracker.internal.post.classification.event.PostClassificationEvent;
import com.dhoon.transfertracker.internal.post.classification.service.PostClassificationOrchestrationService;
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
    private final PostClassificationOrchestrationService orchestrationService;

    @KafkaListener(
            topics = "post.classification.v1",
            groupId = "post-classification-group"
    )
    public void consume(String message) {
        PostClassificationEvent event = objectMapper.readValue(message, PostClassificationEvent.class);

        log.debug("게시물 분류 이벤트 수신 postId={}", event.postId());

        orchestrationService.classifyPost(event.postId());

    }
}
