package com.dhoon.transfertracker.internal.post.classification.producer;

import com.dhoon.transfertracker.internal.post.classification.event.PostClassificationEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

@Component
@Slf4j
@RequiredArgsConstructor
public class PostClassificationProducer {
    private static final String TOPIC = "post.classification.v1";

    private final KafkaTemplate<String, String> kafkaTemplate;
    private final ObjectMapper objectMapper;

    public void publish(PostClassificationEvent event) {
        String key = event.postId().toString();
        String message = objectMapper.writeValueAsString(event);

        kafkaTemplate.send(TOPIC, key, message)
                .whenComplete((result, exception) -> {

                    if (exception != null) {
                        log.error("게시물 분류 이벤트 발생 실패 postId={}", event.postId(), exception);
                        return;
                    }

                    log.debug("게시물 분류 이벤트 발생 성공. postId={}, partition={}, offset={}",
                            event.postId(),
                            result.getRecordMetadata().partition(),
                            result.getRecordMetadata().offset()
                    );

                });
    }

}
