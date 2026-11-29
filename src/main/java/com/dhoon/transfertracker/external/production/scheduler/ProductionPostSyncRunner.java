package com.dhoon.transfertracker.external.production.scheduler;

import com.dhoon.transfertracker.internal.post.domain.PostJournalist;
import com.dhoon.transfertracker.internal.post.sync.service.PostSaveOrchestrationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * Runs the existing post-ingestion pipeline from the production environment.
 * The pipeline saves only unseen external post IDs, then assigns teams and
 * players, translates content, and sends notifications to production members.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ProductionPostSyncRunner {

    private final PostSaveOrchestrationService postSaveOrchestrationService;

    public void syncAllJournalists() {

        log.info("운영 게시물 수집 시작. journalistCount={}", PostJournalist.values().length);

        for (PostJournalist journalist : PostJournalist.values()) {
            try {
                postSaveOrchestrationService.syncPosts(journalist);
                log.info("운영 게시물 수집 완료. journalist={}", journalist);
            } catch (RuntimeException exception) {
                // A failed source must not prevent the next source from being
                // collected in the same run. The next interval retries it.
                log.error(
                        "운영 게시물 수집 실패. journalist={}",
                        journalist,
                        exception
                );
            }
        }

        log.info("운영 게시물 수집 작업 완료.");
    }
}
