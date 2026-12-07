package com.dhoon.transfertracker.internal.post.sync.scheduler;

import com.dhoon.transfertracker.internal.post.sync.service.PostSyncOrchestrationService;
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
        prefix = "app.post.sync",
        name = "enabled",
        havingValue = "true"
)
public class PostSyncScheduler {

    private final PostSyncOrchestrationService orchestrationService;

    @Scheduled(fixedDelayString = "${app.post.sync.fixed-delay:300000}")
    public void syncPosts() {

        log.info("Post 동기화 시작");

        for (PostJournalist journalist : PostJournalist.values()) {
            try {
                orchestrationService.syncPost(journalist);

                log.info(
                        "Post 동기화 성공. journalist={}",
                        journalist
                );

            } catch (Exception e) {
                log.error(
                        "Post 동기화 실패. journalist={}",
                        journalist,
                        e
                );
            }
        }

        log.info("Post 동기화 종료");
    }
}