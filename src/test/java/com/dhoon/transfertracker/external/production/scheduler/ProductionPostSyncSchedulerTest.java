package com.dhoon.transfertracker.external.production.scheduler;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class ProductionPostSyncSchedulerTest {

    @Mock
    private ProductionSchedulerLockExecutor lockExecutor;

    @Mock
    private ProductionPostSyncRunner postSyncRunner;

    @InjectMocks
    private ProductionPostSyncScheduler scheduler;

    @Test
    void 잠금을_얻은_인스턴스만_수집을_실행한다() {

        doAnswer(invocation -> {
            ((Runnable) invocation.getArgument(1)).run();
            return true;
        }).when(lockExecutor).runIfAvailable(eq("veyro.production.post-sync"), any(Runnable.class));

        scheduler.syncNewPosts();

        verify(postSyncRunner).syncAllJournalists();
    }

    @Test
    void 다른_인스턴스가_잠금을_가졌으면_수집하지_않는다() {

        scheduler.syncNewPosts();

        verify(postSyncRunner, never()).syncAllJournalists();
    }
}
