package com.dhoon.transfertracker.external.production.scheduler;

import com.dhoon.transfertracker.internal.post.sync.service.PostProcessingService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ProductionPostRecoverySchedulerTest {

    @Mock private ProductionSchedulerLockExecutor lockExecutor;
    @Mock private PostProcessingService processingService;
    @InjectMocks private ProductionPostRecoveryScheduler scheduler;

    @Test
    void acquiredLockRunsRecovery() {
        when(lockExecutor.runIfAvailable(eq(ProductionPostSyncScheduler.LOCK_NAME), any(Runnable.class)))
                .thenAnswer(invocation -> {
                    ((Runnable) invocation.getArgument(1)).run();
                    return true;
                });
        scheduler.recoverPosts();
        verify(processingService).recoverIncompletePosts();
    }

    @Test
    void unavailableLockSkipsRecovery() {
        scheduler.recoverPosts();
        verify(lockExecutor).runIfAvailable(eq(ProductionPostSyncScheduler.LOCK_NAME), any(Runnable.class));
        verifyNoInteractions(processingService);
    }
}
