package com.dhoon.transfertracker.internal.core.sync.scheduler;

import com.dhoon.transfertracker.internal.core.classification.event.CorePostClassificationEvent;
import com.dhoon.transfertracker.internal.core.classification.producer.CorePostClassificationProducer;
import com.dhoon.transfertracker.internal.core.domain.ClassificationStatus;
import com.dhoon.transfertracker.internal.core.repository.CorePostRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Set;

@Component
@Slf4j
@RequiredArgsConstructor
@ConditionalOnProperty(
        prefix = "app.core-post.classification.recovery",
        name = "enabled",
        havingValue = "true"
)
public class CorePostClassificationRecoveryScheduler {
    private static final int BATCH_SIZE = 100;

    private static final Duration RECOVERY_DELAY =
            Duration.ofMinutes(10);

    private static final Set<ClassificationStatus> RECOVERY_STATUSES =
            Set.of(
                    ClassificationStatus.PENDING,
                    ClassificationStatus.FAILED
            );

    private final CorePostRepository corePostRepository;
    private final CorePostClassificationProducer classificationProducer;



    public void recoverClassification() {
        Instant cutoff = Instant.now().minus(RECOVERY_DELAY);

        List<Long> postIds = corePostRepository.findClassificationRecoveryTargets(RECOVERY_STATUSES, cutoff, PageRequest.of(0, BATCH_SIZE));

        if (postIds.isEmpty()) {
            return;
        }

        log.info("게시물 분류 복구 시작 targetCount={}", postIds.size());

        for (Long postId : postIds) {

            try {
                classificationProducer.publish(new CorePostClassificationEvent(postId));
            } catch (RuntimeException e) {
                log.error("게시물 분류 복구 이벤트 발행 요청 실패 postId={}", postId, e);
            }
        }

        log.info("게시물 분류 복구 이벤트 발행 요청 종료");
    }
}
