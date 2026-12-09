package com.dhoon.transfertracker.internal.sync.transfer.dto.record;

import java.util.List;

public record BulkTransferSyncResult(
        int requestedCount,
        int targetCount,
        int successCount,
        int failCount,
        int duplicateCount,
        long elapsedMillis,
        List<Long> failedPlayerApiIds
) {
}
