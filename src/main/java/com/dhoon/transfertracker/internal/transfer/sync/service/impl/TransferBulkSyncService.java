package com.dhoon.transfertracker.internal.transfer.sync.service.impl;

import com.dhoon.transfertracker.internal.transfer.sync.dto.record.BulkTransferSyncResult;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

@Slf4j
@RequiredArgsConstructor
@Service
public class TransferBulkSyncService {

    private final TransferSyncOrchestrationService orchService;

    public BulkTransferSyncResult syncPlayersTransfers(List<Long> playerApiIds) {

        long startTime = System.nanoTime();

        if (playerApiIds == null) {
            throw new IllegalArgumentException("playerApiIds cannot be null.");
        }

        if (playerApiIds.isEmpty()) {
            log.debug("동기화 대상이 비어있습니다.");
            return new BulkTransferSyncResult(0, 0, 0, 0, 0, 0, List.of());
        }


        List<Long> distinctPlayerApiIds = playerApiIds.stream()
                .distinct()
                .toList();

        List<Long> failedPlayerApiIds = new ArrayList<>();
        int successCount = 0;

        for (Long playerApiId : distinctPlayerApiIds) {

            try {
                orchService.syncPlayerTransfers(playerApiId);
                successCount++;
            } catch (Exception e) {
                failedPlayerApiIds.add(playerApiId);
                log.error("동기화 실패 PlayerApiID = {}", playerApiId, e);
            }

        }

        int failCount = failedPlayerApiIds.size();
        int duplicateCount = playerApiIds.size() - distinctPlayerApiIds.size();

        long elapsedTime = System.nanoTime() - startTime;
        long elapsedMillis = TimeUnit.NANOSECONDS.toMillis(elapsedTime);


        log.info(
                "[BULK TRANSFER SYNC 완료] " +
                        "요청 대상: {}, 중복 제외: {}, 실제 대상: {}, " +
                        "성공: {}, 실패: {}, 소요 시간: {}ms",
                playerApiIds.size(),
                duplicateCount,
                distinctPlayerApiIds.size(),
                successCount,
                failCount,
                elapsedMillis
        );

        return new BulkTransferSyncResult(playerApiIds.size(), distinctPlayerApiIds.size(), successCount, failCount, duplicateCount, elapsedMillis, failedPlayerApiIds);

    }



}
