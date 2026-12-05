package com.dhoon.transfertracker.internal.core.sync.scheduler;

import com.dhoon.transfertracker.internal.core.sync.service.CorePostSyncOrchestrationService;
import com.dhoon.transfertracker.internal.post.domain.PostJournalist;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@Slf4j
@RequiredArgsConstructor
@ConditionalOnProperty(
        prefix = "app.core-post.sync",
        name = "enabled",
        havingValue = "true"
)
public class CorePostSyncScheduler {

    private final CorePostSyncOrchestrationService orchestrationService;

    @Scheduled(fixedDelayString = "${app.core-post.sync.fixed-delay:300000}")
    public void syncPosts() {

        log.info("CorePost 동기화 시작");

        for (PostJournalist journalist : PostJournalist.values()) {
            try {
                orchestrationService.syncPost(journalist);

                log.info(
                        "CorePost 동기화 성공. journalist={}",
                        journalist
                );

            } catch (Exception e) {
                log.error(
                        "CorePost 동기화 실패. journalist={}",
                        journalist,
                        e
                );
            }
        }

        log.info("CorePost 동기화 종료");
    }
}