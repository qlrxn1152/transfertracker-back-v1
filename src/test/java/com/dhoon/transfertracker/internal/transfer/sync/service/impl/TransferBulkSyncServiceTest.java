package com.dhoon.transfertracker.internal.transfer.sync.service.impl;

import com.dhoon.transfertracker.internal.transfer.sync.dto.record.BulkTransferSyncResult;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.core.task.TaskRejectedException;

import java.util.concurrent.atomic.AtomicBoolean;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@Timeout(value = 10, unit = TimeUnit.SECONDS)
class TransferBulkSyncServiceTest {

    private static final int POOL_SIZE = 4;
    private static final int QUEUE_CAPACITY = 100;

    @Mock
    private TransferSyncOrchestrationService orchService;

    private ThreadPoolTaskExecutor transferSyncExecutor;

    private TransferBulkSyncService bulkSyncService;


    // ================================================
    // Test Fixture
    // ================================================

    /**
     * 각 테스트에서 사용할 실제 Thread Pool과
     * TransferBulkSyncService를 생성한다.
     *
     * - Worker Thread는 최대 4개로 제한한다.
     * - 작업 대기열은 최대 100개로 제한한다.
     * - 실제 운영 코드와 동일한 AbortPolicy를 사용한다.
     * - OrchestrationService만 Mock 객체를 사용한다.
     *
     * Executor는 실제 객체를 사용하여 멀티스레드 실행 및
     * Sliding Window 동작을 검증할 수 있도록 한다.
     *
     * 각 테스트는 독립적인 Thread Pool을 사용한다.
     */
    @BeforeEach
    void setUp() {

        transferSyncExecutor = createExecutor();

        bulkSyncService = new TransferBulkSyncService(
                orchService,
                transferSyncExecutor
        );
    }


    /**
     * 테스트용 ThreadPoolTaskExecutor를 생성한다.
     *
     * 실제 Spring Container를 실행하지 않는 단위 테스트이므로
     * initialize()를 직접 호출하여 Executor를 초기화한다.
     *
     * @return 초기화가 완료된 테스트용 Executor
     */
    private ThreadPoolTaskExecutor createExecutor() {

        ThreadPoolTaskExecutor executor =
                new ThreadPoolTaskExecutor();

        executor.setCorePoolSize(POOL_SIZE);
        executor.setMaxPoolSize(POOL_SIZE);
        executor.setQueueCapacity(QUEUE_CAPACITY);

        executor.setThreadNamePrefix("transfer-sync-test-");

        executor.setRejectedExecutionHandler(
                new ThreadPoolExecutor.AbortPolicy()
        );

        executor.initialize();

        return executor;
    }


    /**
     * 각 테스트 종료 후 Thread Pool을 정리한다.
     *
     * 이전 테스트에서 생성한 Worker Thread 및 대기 작업이
     * 다음 테스트에 영향을 주는 것을 방지한다.
     */
    @AfterEach
    void tearDown() {

        if (transferSyncExecutor != null) {
            transferSyncExecutor.shutdown();
        }
    }


    // ================================================
    // Basic Sync
    // ================================================

    @Test
    @DisplayName("모든 선수의 이적 정보 동기화에 성공한다")
    void syncAllPlayersSuccessfully() {

        // given
        List<Long> playerApiIds =
                List.of(100L, 200L, 300L);

        // when
        BulkTransferSyncResult result =
                bulkSyncService.syncPlayersTransfers(playerApiIds);

        // then
        assertResult(result, 3, 3, 3, 0, 0);

        assertThat(result.failedPlayerApiIds()).isEmpty();

        verify(orchService).syncPlayerTransfers(100L);
        verify(orchService).syncPlayerTransfers(200L);
        verify(orchService).syncPlayerTransfers(300L);

        verifyNoMoreInteractions(orchService);
    }


    @Test
    @DisplayName("선수 한 명의 이적 정보를 동기화한다")
    void syncSinglePlayer() {

        // given
        List<Long> playerApiIds = List.of(100L);

        // when
        BulkTransferSyncResult result =
                bulkSyncService.syncPlayersTransfers(playerApiIds);

        // then
        assertResult(result, 1, 1, 1, 0, 0);

        assertThat(result.failedPlayerApiIds()).isEmpty();

        verify(orchService).syncPlayerTransfers(100L);

        verifyNoMoreInteractions(orchService);
    }


    // ================================================
    // Input Validation
    // ================================================

    @Test
    @DisplayName("동기화 대상 목록이 null이면 예외가 발생한다")
    void throwExceptionWhenPlayerApiIdsIsNull() {

        // when & then
        assertThatThrownBy(
                () -> bulkSyncService.syncPlayersTransfers(null)
        )
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("playerApiIds cannot be null.");

        verifyNoInteractions(orchService);
    }


    @Test
    @DisplayName("동기화 대상이 비어 있으면 빈 결과를 반환한다")
    void returnEmptyResultWhenPlayerApiIdsIsEmpty() {

        // when
        BulkTransferSyncResult result =
                bulkSyncService.syncPlayersTransfers(List.of());

        // then
        assertResult(result, 0, 0, 0, 0, 0);

        assertThat(result.elapsedMillis()).isZero();
        assertThat(result.failedPlayerApiIds()).isEmpty();

        verifyNoInteractions(orchService);
    }


    // ================================================
    // Duplicate Player
    // ================================================

    @Test
    @DisplayName("중복된 선수 API ID는 한 번만 동기화한다")
    void syncDistinctPlayerApiIds() {

        // given
        List<Long> playerApiIds =
                List.of(100L, 200L, 100L, 300L, 200L);

        // when
        BulkTransferSyncResult result =
                bulkSyncService.syncPlayersTransfers(playerApiIds);

        // then
        assertResult(result, 5, 3, 3, 0, 2);

        assertThat(result.failedPlayerApiIds()).isEmpty();

        verify(orchService, times(1)).syncPlayerTransfers(100L);
        verify(orchService, times(1)).syncPlayerTransfers(200L);
        verify(orchService, times(1)).syncPlayerTransfers(300L);

        verifyNoMoreInteractions(orchService);
    }


    @Test
    @DisplayName("모든 선수 API ID가 동일하면 한 번만 동기화한다")
    void syncOnlyOnceWhenAllPlayerApiIdsAreDuplicated() {

        // given
        List<Long> playerApiIds =
                List.of(100L, 100L, 100L, 100L);

        // when
        BulkTransferSyncResult result =
                bulkSyncService.syncPlayersTransfers(playerApiIds);

        // then
        assertResult(result, 4, 1, 1, 0, 3);

        assertThat(result.failedPlayerApiIds()).isEmpty();

        verify(orchService, times(1)).syncPlayerTransfers(100L);

        verifyNoMoreInteractions(orchService);
    }


    // ================================================
    // Sync Failure
    // ================================================

    @Test
    @DisplayName("특정 선수의 동기화가 실패해도 나머지 선수를 동기화한다")
    void continueSyncWhenOnePlayerFails() {

        // given
        List<Long> playerApiIds =
                List.of(100L, 200L, 300L);

        given(orchService.syncPlayerTransfers(100L))
                .willReturn(null);

        given(orchService.syncPlayerTransfers(300L))
                .willReturn(null);

        given(orchService.syncPlayerTransfers(200L))
                .willThrow(new RuntimeException("동기화 실패"));

        // when
        BulkTransferSyncResult result =
                bulkSyncService.syncPlayersTransfers(playerApiIds);

        // then
        assertResult(result, 3, 3, 2, 1, 0);

        assertThat(result.failedPlayerApiIds())
                .containsExactly(200L);

        verify(orchService).syncPlayerTransfers(100L);
        verify(orchService).syncPlayerTransfers(200L);
        verify(orchService).syncPlayerTransfers(300L);

        verifyNoMoreInteractions(orchService);
    }


    @Test
    @DisplayName("모든 선수의 동기화가 실패하면 전체 실패 결과를 반환한다")
    void failAllPlayers() {

        // given
        List<Long> playerApiIds =
                List.of(100L, 200L, 300L);

        given(orchService.syncPlayerTransfers(anyLong()))
                .willThrow(new RuntimeException("동기화 실패"));

        // when
        BulkTransferSyncResult result =
                bulkSyncService.syncPlayersTransfers(playerApiIds);

        // then
        assertResult(result, 3, 3, 0, 3, 0);

        // 병렬 처리에서는 실패 결과의 수집 순서를 보장하지 않는다.
        assertThat(result.failedPlayerApiIds())
                .containsExactlyInAnyOrder(100L, 200L, 300L);

        verify(orchService).syncPlayerTransfers(100L);
        verify(orchService).syncPlayerTransfers(200L);
        verify(orchService).syncPlayerTransfers(300L);

        verifyNoMoreInteractions(orchService);
    }


    @Test
    @DisplayName("첫 번째 대상 선수의 동기화가 실패해도 다른 선수를 처리한다")
    void continueSyncWhenFirstPlayerFails() {

        // given
        List<Long> playerApiIds =
                List.of(100L, 200L, 300L);

        given(orchService.syncPlayerTransfers(200L))
                .willReturn(null);

        given(orchService.syncPlayerTransfers(300L))
                .willReturn(null);

        given(orchService.syncPlayerTransfers(100L))
                .willThrow(new RuntimeException("첫 번째 선수 실패"));

        // when
        BulkTransferSyncResult result =
                bulkSyncService.syncPlayersTransfers(playerApiIds);

        // then
        assertResult(result, 3, 3, 2, 1, 0);

        assertThat(result.failedPlayerApiIds())
                .containsExactly(100L);

        // 실제 실행 순서는 검증하지 않는다.
        verify(orchService).syncPlayerTransfers(100L);
        verify(orchService).syncPlayerTransfers(200L);
        verify(orchService).syncPlayerTransfers(300L);

        verifyNoMoreInteractions(orchService);
    }


    @Test
    @DisplayName("마지막 대상 선수의 동기화가 실패해도 다른 성공 결과를 집계한다")
    void preserveSuccessCountWhenLastPlayerFails() {

        // given
        List<Long> playerApiIds =
                List.of(100L, 200L, 300L);

        given(orchService.syncPlayerTransfers(100L))
                .willReturn(null);

        given(orchService.syncPlayerTransfers(200L))
                .willReturn(null);

        given(orchService.syncPlayerTransfers(300L))
                .willThrow(new RuntimeException("마지막 선수 실패"));

        // when
        BulkTransferSyncResult result =
                bulkSyncService.syncPlayersTransfers(playerApiIds);

        // then
        assertResult(result, 3, 3, 2, 1, 0);

        assertThat(result.failedPlayerApiIds())
                .containsExactly(300L);

        verify(orchService).syncPlayerTransfers(100L);
        verify(orchService).syncPlayerTransfers(200L);
        verify(orchService).syncPlayerTransfers(300L);

        verifyNoMoreInteractions(orchService);
    }


    // ================================================
    // Player API ID Validation
    // ================================================

    @Test
    @DisplayName("null 선수 API ID의 검증을 OrchestrationService에 위임한다")
    void delegateNullPlayerApiIdValidation() {

        // given
        List<Long> playerApiIds =
                Arrays.asList(100L, null, 200L);

        given(orchService.syncPlayerTransfers(100L))
                .willReturn(null);

        given(orchService.syncPlayerTransfers(200L))
                .willReturn(null);

        given(orchService.syncPlayerTransfers(isNull()))
                .willThrow(
                        new IllegalArgumentException("잘못된 선수 ID")
                );

        // when
        BulkTransferSyncResult result =
                bulkSyncService.syncPlayersTransfers(playerApiIds);

        // then
        assertResult(result, 3, 3, 2, 1, 0);

        assertThat(result.failedPlayerApiIds())
                .hasSize(1)
                .containsNull();

        verify(orchService).syncPlayerTransfers(100L);
        verify(orchService).syncPlayerTransfers(isNull());
        verify(orchService).syncPlayerTransfers(200L);

        verifyNoMoreInteractions(orchService);
    }


    @Test
    @DisplayName("음수 선수 API ID의 검증을 OrchestrationService에 위임한다")
    void delegateNegativePlayerApiIdValidation() {

        // given
        List<Long> playerApiIds =
                List.of(100L, -1L, 200L);

        given(orchService.syncPlayerTransfers(100L))
                .willReturn(null);

        given(orchService.syncPlayerTransfers(200L))
                .willReturn(null);

        given(orchService.syncPlayerTransfers(-1L))
                .willThrow(
                        new IllegalArgumentException("잘못된 선수 ID")
                );

        // when
        BulkTransferSyncResult result =
                bulkSyncService.syncPlayersTransfers(playerApiIds);

        // then
        assertResult(result, 3, 3, 2, 1, 0);

        assertThat(result.failedPlayerApiIds())
                .containsExactly(-1L);

        verify(orchService).syncPlayerTransfers(100L);
        verify(orchService).syncPlayerTransfers(-1L);
        verify(orchService).syncPlayerTransfers(200L);

        verifyNoMoreInteractions(orchService);
    }


    @Test
    @DisplayName("0인 선수 API ID의 검증을 OrchestrationService에 위임한다")
    void delegateZeroPlayerApiIdValidation() {

        // given
        List<Long> playerApiIds =
                List.of(100L, 0L, 200L);

        given(orchService.syncPlayerTransfers(100L))
                .willReturn(null);

        given(orchService.syncPlayerTransfers(200L))
                .willReturn(null);

        given(orchService.syncPlayerTransfers(0L))
                .willThrow(
                        new IllegalArgumentException("잘못된 선수 ID")
                );

        // when
        BulkTransferSyncResult result =
                bulkSyncService.syncPlayersTransfers(playerApiIds);

        // then
        assertResult(result, 3, 3, 2, 1, 0);

        assertThat(result.failedPlayerApiIds())
                .containsExactly(0L);

        verify(orchService).syncPlayerTransfers(100L);
        verify(orchService).syncPlayerTransfers(0L);
        verify(orchService).syncPlayerTransfers(200L);

        verifyNoMoreInteractions(orchService);
    }


    // ================================================
    // Result Aggregation
    // ================================================

    @Test
    @DisplayName("중복 제거 이후 모든 고유 선수를 정확히 한 번씩 동기화한다")
    void syncAllUniquePlayersWithoutExecutionOrder() {

        // given
        List<Long> playerApiIds =
                List.of(300L, 100L, 300L, 200L, 100L);

        // when
        BulkTransferSyncResult result =
                bulkSyncService.syncPlayersTransfers(playerApiIds);

        // then
        assertResult(result, 5, 3, 3, 0, 2);

        // 병렬 처리에서는 입력 순서와 실제 실행 순서가 다를 수 있다.
        verify(orchService, times(1)).syncPlayerTransfers(300L);
        verify(orchService, times(1)).syncPlayerTransfers(100L);
        verify(orchService, times(1)).syncPlayerTransfers(200L);

        verifyNoMoreInteractions(orchService);
    }


    @Test
    @DisplayName("중복된 선수의 동기화가 실패해도 실패 건수는 한 번만 집계한다")
    void countDuplicatedFailedPlayerOnlyOnce() {

        // given
        List<Long> playerApiIds =
                List.of(100L, 200L, 100L, 300L, 100L);

        given(orchService.syncPlayerTransfers(200L))
                .willReturn(null);

        given(orchService.syncPlayerTransfers(300L))
                .willReturn(null);

        given(orchService.syncPlayerTransfers(100L))
                .willThrow(new RuntimeException("동기화 실패"));

        // when
        BulkTransferSyncResult result =
                bulkSyncService.syncPlayersTransfers(playerApiIds);

        // then
        assertResult(result, 5, 3, 2, 1, 2);

        assertThat(result.failedPlayerApiIds())
                .containsExactly(100L);

        verify(orchService, times(1)).syncPlayerTransfers(100L);
        verify(orchService).syncPlayerTransfers(200L);
        verify(orchService).syncPlayerTransfers(300L);

        verifyNoMoreInteractions(orchService);
    }


    @Test
    @DisplayName("동기화 작업의 실행 시간은 0 이상이다")
    void measureElapsedTime() {

        // given
        List<Long> playerApiIds =
                List.of(100L, 200L);

        // when
        BulkTransferSyncResult result =
                bulkSyncService.syncPlayersTransfers(playerApiIds);

        // then
        assertThat(result.elapsedMillis())
                .isGreaterThanOrEqualTo(0L);
    }


    // ================================================
    // Multi Thread
    // ================================================

    @Test
    @DisplayName("여러 Worker Thread에서 선수 동기화 작업을 동시에 실행한다")
    void executePlayersConcurrently() {

        // given
        List<Long> playerApiIds =
                List.of(100L, 200L, 300L, 400L);

        /*
         * 실제 작업을 실행한 Worker Thread의 이름을 저장한다.
         *
         * 여러 Worker Thread가 동시에 접근하므로
         * Thread-safe한 Set을 사용한다.
         */
        Set<String> workerThreadNames =
                ConcurrentHashMap.newKeySet();

        String callerThreadName =
                Thread.currentThread().getName();

        /*
         * 4개의 Worker Thread가 모두 작업을 시작할 때까지
         * 각 작업을 대기시키기 위한 Fixture이다.
         *
         * 순차 처리라면 첫 번째 작업이 나머지 작업의 시작을
         * 기다리다가 제한 시간 내에 완료되지 못한다.
         */
        CountDownLatch startedLatch =
                new CountDownLatch(POOL_SIZE);

        given(orchService.syncPlayerTransfers(anyLong()))
                .willAnswer(invocation -> {

                    workerThreadNames.add(
                            Thread.currentThread().getName()
                    );

                    startedLatch.countDown();

                    boolean allWorkersStarted =
                            startedLatch.await(
                                    3,
                                    TimeUnit.SECONDS
                            );

                    assertThat(allWorkersStarted)
                            .as("4개의 작업이 동시에 실행되어야 한다")
                            .isTrue();

                    return null;
                });

        // when
        BulkTransferSyncResult result =
                bulkSyncService.syncPlayersTransfers(playerApiIds);

        // then
        assertResult(result, 4, 4, 4, 0, 0);

        assertThat(startedLatch.getCount())
                .isZero();

        assertThat(workerThreadNames)
                .hasSize(POOL_SIZE)
                .doesNotContain(callerThreadName)
                .allMatch(name ->
                        name.startsWith("transfer-sync-test-")
                );

        verify(orchService, times(4))
                .syncPlayerTransfers(anyLong());

        verifyNoMoreInteractions(orchService);
    }


    // ================================================
    // Sliding Window
    // ================================================

    @Test
    @DisplayName("첫 번째 작업이 완료되지 않아도 완료된 작업을 수집하여 다음 작업을 제출한다")
    void submitNextTaskWhenAnotherTaskCompletes() {

        // given
        List<Long> playerApiIds =
                List.of(100L, 200L, 300L, 400L, 500L);

        /*
         * 최초 4개의 작업이 모두 시작됐는지 확인하기 위한 Fixture.
         *
         * 최초 Window에 해당하는 4개 작업이 모두 시작된 이후
         * 첫 번째 작업을 제외한 나머지 작업을 완료시킨다.
         */
        CountDownLatch initialTasksStarted =
                new CountDownLatch(POOL_SIZE);

        /*
         * 다섯 번째 작업이 시작될 때까지
         * 첫 번째 작업의 완료를 지연시키기 위한 Fixture.
         *
         * 첫 번째 작업이 완료되지 않았더라도
         * 다른 작업의 완료 결과를 수집하고 새로운 작업을
         * 제출할 수 있는지 검증한다.
         */
        CountDownLatch fifthTaskStarted =
                new CountDownLatch(1);

        given(orchService.syncPlayerTransfers(anyLong()))
                .willAnswer(invocation -> {

                    Long playerApiId =
                            invocation.getArgument(0);

                    // 다섯 번째 작업이 시작되면 첫 번째 작업을 해제한다.
                    if (playerApiId.equals(500L)) {

                        fifthTaskStarted.countDown();

                        return null;
                    }

                    // 최초 Window의 모든 작업이 시작될 때까지 대기
                    initialTasksStarted.countDown();

                    assertThat(
                            initialTasksStarted.await(
                                    3,
                                    TimeUnit.SECONDS
                            )
                    )
                            .as("최초 4개의 작업이 실행되어야 한다")
                            .isTrue();

                    // 첫 번째 작업은 다섯 번째 작업이 시작될 때까지 대기
                    if (playerApiId.equals(100L)) {

                        assertThat(
                                fifthTaskStarted.await(
                                        3,
                                        TimeUnit.SECONDS
                                )
                        )
                                .as("첫 번째 작업 완료 전에 다섯 번째 작업이 실행되어야 한다")
                                .isTrue();
                    }

                    return null;
                });

        // when
        BulkTransferSyncResult result =
                bulkSyncService.syncPlayersTransfers(playerApiIds);

        // then
        assertResult(result, 5, 5, 5, 0, 0);

        assertThat(initialTasksStarted.getCount())
                .isZero();

        assertThat(fifthTaskStarted.getCount())
                .isZero();

        verify(orchService).syncPlayerTransfers(100L);
        verify(orchService).syncPlayerTransfers(200L);
        verify(orchService).syncPlayerTransfers(300L);
        verify(orchService).syncPlayerTransfers(400L);
        verify(orchService).syncPlayerTransfers(500L);

        verifyNoMoreInteractions(orchService);
    }

    @Test
    @DisplayName("작업 제출이 거부되면 BulkSync를 종료한다")
    void throwExceptionWhenTaskRejected() {

        // given
        transferSyncExecutor.shutdown();

        List<Long> playerApiIds = List.of(100L, 200L);

        // when & then
        assertThatThrownBy(() ->
                bulkSyncService.syncPlayersTransfers(playerApiIds)
        )
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Transfer sync task rejected.")
                .hasCauseInstanceOf(TaskRejectedException.class);

        verifyNoInteractions(orchService);
    }

    @Test
    @DisplayName("인터럽트 발생 시 Caller Thread의 인터럽트 상태를 복원한다")
    void restoreInterruptStatusWhenInterrupted() {

        // given
        List<Long> playerApiIds = List.of(100L);

        try {

            Thread.currentThread().interrupt();

            // when & then
            assertThatThrownBy(() ->
                    bulkSyncService.syncPlayersTransfers(playerApiIds)
            )
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessage("Transfer sync interrupted.")
                    .hasCauseInstanceOf(InterruptedException.class);

            assertThat(Thread.currentThread().isInterrupted())
                    .isTrue();

        } finally {

            // 다른 테스트에 영향을 주지 않도록 인터럽트 상태 제거
            Thread.interrupted();
        }
    }

    @Test
    @DisplayName("Worker Thread에서 처리되지 않은 예외가 발생하면 BulkSync를 종료한다")
    void throwExceptionWhenWorkerExecutionFails() {

        // given
        AssertionError workerError =
                new AssertionError("Worker execution failed.");

        given(orchService.syncPlayerTransfers(100L))
                .willThrow(workerError);

        // when & then
        assertThatThrownBy(() ->
                bulkSyncService.syncPlayersTransfers(List.of(100L))
        )
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Transfer sync execution failed.")
                .hasCause(workerError);

        verify(orchService).syncPlayerTransfers(100L);
    }

    @Test
    @DisplayName("BulkSync 비정상 종료 시 실행 중인 미수집 작업에 취소를 요청한다")
    void cancelInFlightTasksWhenExecutionFails()
            throws InterruptedException {

        // given
        List<Long> playerApiIds = List.of(100L, 200L);

        /*
         * 선수 200의 작업이 실제로 시작됐는지 확인하는 Fixture.
         *
         * 선수 100은 선수 200의 작업이 시작된 이후에
         * 예외를 발생시키도록 제어한다.
         */
        CountDownLatch workerStartedLatch =
                new CountDownLatch(1);

        /*
         * 실행 중인 선수 200의 작업을 대기시키는 Fixture.
         *
         * BulkSync가 비정상 종료되면 cancel(true)를 통해
         * 대기 중인 Worker에 인터럽트가 전달되어야 한다.
         */
        CountDownLatch workerReleaseLatch =
                new CountDownLatch(1);

        /*
         * Worker가 실제로 인터럽트를 전달받았는지
         * 테스트 스레드에서 확인하기 위한 Fixture.
         */
        CountDownLatch interruptedLatch =
                new CountDownLatch(1);

        AtomicBoolean workerInterrupted =
                new AtomicBoolean(false);

        AssertionError workerError =
                new AssertionError("Worker execution failed.");

        given(orchService.syncPlayerTransfers(100L))
                .willAnswer(invocation -> {

                    assertThat(
                            workerStartedLatch.await(
                                    3, TimeUnit.SECONDS
                            )
                    ).isTrue();

                    throw workerError;
                });

        given(orchService.syncPlayerTransfers(200L))
                .willAnswer(invocation -> {

                    workerStartedLatch.countDown();

                    try {

                        workerReleaseLatch.await();

                    } catch (InterruptedException e) {

                        workerInterrupted.set(true);

                        interruptedLatch.countDown();

                        Thread.currentThread().interrupt();
                    }

                    return null;
                });

        try {

            // when & then
            assertThatThrownBy(() ->
                    bulkSyncService.syncPlayersTransfers(playerApiIds)
            )
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessage("Transfer sync execution failed.")
                    .hasCause(workerError);

            // Worker Thread에 인터럽트가 전달됐는지 검증
            assertThat(
                    interruptedLatch.await(
                            3, TimeUnit.SECONDS
                    )
            ).isTrue();

            assertThat(workerInterrupted.get())
                    .isTrue();

            verify(orchService).syncPlayerTransfers(100L);
            verify(orchService).syncPlayerTransfers(200L);

        } finally {

            // 테스트 실패 시에도 Worker가 무한 대기하지 않도록 해제
            workerReleaseLatch.countDown();
        }
    }

    // ================================================
    // Common Assertion
    // ================================================

    /**
     * BulkSyncService의 동기화 결과를 공통으로 검증한다.
     *
     * 검증 항목:
     * - 요청 건수
     * - 실제 동기화 대상 건수
     * - 성공 및 실패 건수
     * - 중복 제외 건수
     * - 실행 시간
     * - 실패 선수 목록 크기
     *
     * 결과 집계의 일관성을 검증하기 위해 다음 조건도 확인한다.
     *
     * 요청 건수 = 실제 처리 대상 + 중복 제외 건수
     * 실제 처리 대상 = 성공 건수 + 실패 건수
     */
    private void assertResult(
            BulkTransferSyncResult result,
            int requestedCount,
            int targetCount,
            int successCount,
            int failCount,
            int duplicateCount
    ) {

        assertThat(result).isNotNull();

        assertThat(result.requestedCount())
                .isEqualTo(requestedCount);

        assertThat(result.targetCount())
                .isEqualTo(targetCount);

        assertThat(result.successCount())
                .isEqualTo(successCount);

        assertThat(result.failCount())
                .isEqualTo(failCount);

        assertThat(result.duplicateCount())
                .isEqualTo(duplicateCount);

        assertThat(result.elapsedMillis())
                .isGreaterThanOrEqualTo(0L);

        assertThat(result.failedPlayerApiIds())
                .hasSize(failCount);

        // 요청 건수 = 실제 처리 대상 + 중복 제외 건수
        assertThat(result.requestedCount())
                .isEqualTo(
                        result.targetCount()
                                + result.duplicateCount()
                );

        // 실제 처리 대상 = 성공 건수 + 실패 건수
        assertThat(result.targetCount())
                .isEqualTo(
                        result.successCount()
                                + result.failCount()
                );
    }
}