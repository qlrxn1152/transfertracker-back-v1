package com.dhoon.transfertracker.internal.transfer.sync.service.impl;

import com.dhoon.transfertracker.internal.transfer.sync.dto.record.BulkTransferSyncResult;
import com.dhoon.transfertracker.internal.transfer.sync.dto.record.PlayerTransferSyncResult;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.task.TaskRejectedException;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorCompletionService;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

@Slf4j
@Service
public class TransferBulkSyncService {

    private final TransferSyncOrchestrationService orchService;
    private final ThreadPoolTaskExecutor transferSyncExecutor;

    public TransferBulkSyncService(
            TransferSyncOrchestrationService orchService,
            @Qualifier("transferSyncExecutor")
            ThreadPoolTaskExecutor transferSyncExecutor
    ) {
        this.orchService = orchService;
        this.transferSyncExecutor = transferSyncExecutor;
    }

    public BulkTransferSyncResult syncPlayersTransfers(
            List<Long> playerApiIds
    ) {

        long startTime = System.nanoTime();

        if (playerApiIds == null) {
            throw new IllegalArgumentException(
                    "playerApiIds cannot be null."
            );
        }

        if (playerApiIds.isEmpty()) {
            log.debug("동기화 대상이 비어있습니다.");

            return new BulkTransferSyncResult(
                    0, 0, 0, 0, 0, 0, List.of()
            );
        }

        List<Long> distinctPlayerApiIds =
                playerApiIds.stream()
                        .distinct()
                        .toList();

        int targetCount = distinctPlayerApiIds.size();
        int windowSize = transferSyncExecutor.getCorePoolSize();

        int submittedCount = 0;
        int completedCount = 0;
        int successCount = 0;

        List<Long> failedPlayerApiIds = new ArrayList<>();

        // 제출되었지만 아직 결과를 수집하지 않은 작업 관리
        Set<Future<PlayerTransferSyncResult>> inFlightFutures = new HashSet<>();

        ExecutorCompletionService<PlayerTransferSyncResult> completionService =
                new ExecutorCompletionService<>(transferSyncExecutor);

        try {

            // 최초 Window 크기만큼 작업 제출
            while (submittedCount < targetCount
                    && submittedCount < windowSize) {

                Long playerApiId =
                        distinctPlayerApiIds.get(submittedCount);

                Future<PlayerTransferSyncResult> future =
                        completionService.submit(
                                () -> syncSinglePlayer(playerApiId)
                        );

                inFlightFutures.add(future);

                submittedCount++;
            }

            // 완료된 작업 수집 및 새로운 작업 제출
            while (completedCount < targetCount) {

                Future<PlayerTransferSyncResult> future =
                        completionService.take();

                // 완료된 작업은 관리 대상에서 제거
                inFlightFutures.remove(future);

                PlayerTransferSyncResult result = future.get();

                completedCount++;

                if (result.success()) {
                    successCount++;
                } else {
                    failedPlayerApiIds.add(result.playerApiId());
                }

                // 작업 하나가 완료되면 새로운 작업 하나 제출
                if (submittedCount < targetCount) {

                    Long playerApiId =
                            distinctPlayerApiIds.get(submittedCount);

                    Future<PlayerTransferSyncResult> nextFuture =
                            completionService.submit(
                                    () -> syncSinglePlayer(playerApiId)
                            );

                    inFlightFutures.add(nextFuture);

                    submittedCount++;
                }
            }

        } catch (TaskRejectedException e) {

            log.error(
                    "[BULK TRANSFER SYNC] 작업 제출 거부. " +
                            "전체 대상: {}, 제출: {}, 완료 수집: {}",
                    targetCount,
                    submittedCount,
                    completedCount,
                    e
            );

            throw new IllegalStateException(
                    "Transfer sync task rejected.", e
            );

        } catch (InterruptedException e) {

            Thread.currentThread().interrupt();

            log.warn(
                    "[BULK TRANSFER SYNC] 인터럽트 발생. " +
                            "전체 대상: {}, 제출: {}, 완료 수집: {}",
                    targetCount,
                    submittedCount,
                    completedCount
            );

            throw new IllegalStateException(
                    "Transfer sync interrupted.", e
            );

        } catch (ExecutionException e) {

            log.error(
                    "[BULK TRANSFER SYNC] 작업 실행 중 예외 발생",
                    e
            );

            throw new IllegalStateException(
                    "Transfer sync execution failed.",
                    e.getCause()
            );

        } finally {

            cancelInFlightTasks(inFlightFutures);
        }

        int failCount = failedPlayerApiIds.size();

        int duplicateCount =
                playerApiIds.size() - targetCount;

        long elapsedMillis =
                TimeUnit.NANOSECONDS.toMillis(
                        System.nanoTime() - startTime
                );

        log.info(
                "[BULK TRANSFER SYNC 완료] " +
                        "요청 대상: {}, 중복 제외: {}, 실제 대상: {}, " +
                        "성공: {}, 실패: {}, 소요 시간: {}ms",
                playerApiIds.size(),
                duplicateCount,
                targetCount,
                successCount,
                failCount,
                elapsedMillis
        );

        return new BulkTransferSyncResult(
                playerApiIds.size(),
                targetCount,
                successCount,
                failCount,
                duplicateCount,
                elapsedMillis,
                failedPlayerApiIds
        );
    }

    /**
     * Worker Thread에서 개별 선수의 이적 정보를 동기화한다.
     *
     * 공유된 성공 건수 및 실패 목록을 직접 변경하지 않고
     * 개별 선수의 동기화 결과만 반환한다.
     */
    private PlayerTransferSyncResult syncSinglePlayer(
            Long playerApiId
    ) {

        try {

            orchService.syncPlayerTransfers(playerApiId);

            return new PlayerTransferSyncResult(
                    playerApiId,
                    true
            );

        } catch (Exception e) {

            log.error(
                    "동기화 실패 PlayerApiID = {}",
                    playerApiId,
                    e
            );

            return new PlayerTransferSyncResult(
                    playerApiId,
                    false
            );
        }
    }

    /**
     * 제출되었지만 아직 결과를 수집하지 않은 작업에 취소를 요청한다.
     *
     * 대기 중인 작업은 실행을 방지하고,
     * 실행 중인 작업에는 인터럽트를 요청한다.
     *
     * 이미 완료되거나 커밋된 작업은 롤백하지 않는다.
     * 공유 Thread Pool 자체는 종료하지 않는다.
     */
    private void cancelInFlightTasks(Set<Future<PlayerTransferSyncResult>> inFlightFutures) {

        if (inFlightFutures.isEmpty()) {
            return;
        }

        int cancelledCount = 0;

        for (Future<PlayerTransferSyncResult> future : inFlightFutures) {

            if (future.cancel(true)) {
                cancelledCount++;
            }
        }

        log.warn(
                "[BULK TRANSFER SYNC] 미수집 작업: {}, 취소 요청 성공: {}",
                inFlightFutures.size(),
                cancelledCount
        );
    }
}