package com.dhoon.transfertracker.internal.transfer.sync.dto.record;

import java.util.List;

public record TransferPlayerSyncData(Long playerId, String playerName, List<PlayerTransferSyncData> transfers) {
}
