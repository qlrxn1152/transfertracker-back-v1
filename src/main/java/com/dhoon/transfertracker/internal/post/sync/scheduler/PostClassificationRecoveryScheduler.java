package com.dhoon.transfertracker.internal.post.sync.scheduler;

import com.dhoon.transfertracker.internal.post.classification.event.PostClassificationEvent;
import com.dhoon.transfertracker.internal.post.classification.producer.PostClassificationProducer;
import com.dhoon.transfertracker.internal.post.domain.ClassificationStatus;
import com.dhoon.transfertracker.internal.post.repository.PostRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Set;

@Component
@Slf4j
@RequiredArgsConstructor
@ConditionalOnProperty(
        prefix = "app.post.classification.recovery",
        name = "enabled",
        havingValue = "true"
)
public class PostClassificationRecoveryScheduler {
    private static final int BATCH_SIZE = 100;

    private static final Duration RECOVERY_DELAY = Duration.ofMinutes(10);

    private static final Set<ClassificationStatus> RECOVERY_STATUSES =
            Set.of(
                    ClassificationStatus.PENDING,
                    ClassificationStatus.FAILED
            );

    private final PostRepository postRepository;



    private final PostClassificationProducer classificationProducer;


    @Scheduled(fixedDelayString = "${app.post.classification.recovery.fixed-delay:600000}")
    public void recoverClassification() {
        Instant cutoff = Instant.now().minus(RECOVERY_DELAY);

        List<Long> postIds = postRepository.findClassificationRecoveryTargets(RECOVERY_STATUSES, cutoff, PageRequest.of(0, BATCH_SIZE));

        if (postIds.isEmpty()) {
            return;
        }

        log.info("게시물 분류 복구 시작 targetCount={}", postIds.size());

        for (Long postId : postIds) {

            try {
                classificationProducer.publish(new PostClassificationEvent(postId));
            } catch (RuntimeException e) {
                log.error("게시물 분류 복구 이벤트 발행 요청 실패 postId={}", postId, e);
            }
        }

        log.info("게시물 분류 복구 이벤트 발행 요청 종료");
    }
}
