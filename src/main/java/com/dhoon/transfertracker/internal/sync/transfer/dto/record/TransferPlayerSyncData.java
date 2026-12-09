package com.dhoon.transfertracker.internal.sync.transfer.dto.record;

import java.util.List;

public record TransferPlayerSyncData(Long playerId, String playerName, List<PlayerTransferSyncData> transfers) {
}
