package com.dhoon.transfertracker.external.production.scheduler;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Production-only entry point for newly published journalist posts. It is
 * disabled by default so local imports and development never trigger pushes.
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(
        prefix = "production.post-sync",
        name = "enabled",
        havingValue = "true"
)
public class ProductionPostSyncScheduler {

    private static final String LOCK_NAME = "veyro.production.post-sync";

    private final ProductionSchedulerLockExecutor lockExecutor;
    private final ProductionPostSyncRunner postSyncRunner;

    @Scheduled(
            fixedDelayString = "${production.post-sync.fixed-delay}",
            initialDelayString = "${production.post-sync.initial-delay}"
    )
    public void syncNewPosts() {

        log.info("운영 게시물 자동 수집을 시작합니다.");

        boolean executed = lockExecutor.runIfAvailable(
                LOCK_NAME,
                postSyncRunner::syncAllJournalists
        );

        if (!executed) {
            log.info("다른 인스턴스에서 운영 게시물 수집을 실행 중입니다.");
            return;
        }

        log.info("운영 게시물 자동 수집을 완료했습니다.");
    }
}
