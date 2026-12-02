package com.dhoon.transfertracker.internal.transfer.query.dto.record;

import com.dhoon.transfertracker.internal.player.domain.Player;

import java.util.List;

public record PlayerTransfers(
        String playerName,
        List<PlayerTransferItem> transfers
) {

    public static PlayerTransfers create(Player player, List<PlayerTransferItem> transfers) {
        return new PlayerTransfers(
                player.getDisplayName(),
                transfers
        );

    }
}
