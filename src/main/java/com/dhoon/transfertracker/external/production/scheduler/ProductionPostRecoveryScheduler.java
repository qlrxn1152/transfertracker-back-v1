package com.dhoon.transfertracker.external.production.scheduler;

import com.dhoon.transfertracker.internal.post.sync.service.PostProcessingService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "production.post-recovery", name = "enabled", havingValue = "true")
public class ProductionPostRecoveryScheduler {

    private final ProductionSchedulerLockExecutor lockExecutor;
    private final PostProcessingService processingService;

    @Scheduled(fixedDelayString = "${production.post-recovery.fixed-delay:PT5M}",
               initialDelayString = "${production.post-recovery.initial-delay:PT3M}")
    public void recoverPosts() {
        if (!lockExecutor.runIfAvailable(ProductionPostSyncScheduler.LOCK_NAME,
                processingService::recoverIncompletePosts)) {
            log.info("게시물 복구 생략: 수집 또는 복구 작업 실행 중");
        }
    }
}
