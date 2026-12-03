package com.dhoon.transfertracker.internal.transfer.sync.dto.record;

public record PlayerTransferSyncResult(
        Long playerApiId,
        boolean success
) {
}