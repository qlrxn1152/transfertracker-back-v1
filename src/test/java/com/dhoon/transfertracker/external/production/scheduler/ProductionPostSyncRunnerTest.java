package com.dhoon.transfertracker.external.production.scheduler;

import com.dhoon.transfertracker.internal.post.domain.PostJournalist;
import com.dhoon.transfertracker.internal.post.sync.service.PostSaveOrchestrationService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class ProductionPostSyncRunnerTest {

    @Mock
    private PostSaveOrchestrationService postSaveOrchestrationService;

    @InjectMocks
    private ProductionPostSyncRunner runner;

    @Test
    void 모든_기자를_순차적으로_수집한다() {

        runner.syncAllJournalists();

        for (PostJournalist journalist : PostJournalist.values()) {
            verify(postSaveOrchestrationService).syncPosts(journalist);
        }
    }

    @Test
    void 한_기자의_수집이_실패해도_다음_기자를_계속_수집한다() {

        doThrow(new IllegalStateException("X API error"))
                .when(postSaveOrchestrationService)
                .syncPosts(PostJournalist.FABRIZIO_ROMANO);

        runner.syncAllJournalists();

        verify(postSaveOrchestrationService)
                .syncPosts(PostJournalist.DAVID_ORNSTEIN);
        verify(postSaveOrchestrationService)
                .syncPosts(PostJournalist.DI_MARZIO);
    }
}
