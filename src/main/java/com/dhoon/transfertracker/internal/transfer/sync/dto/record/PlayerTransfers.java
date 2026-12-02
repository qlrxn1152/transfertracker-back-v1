package com.dhoon.transfertracker.internal.transfer.sync.dto.record;

import com.dhoon.transfertracker.internal.player.domain.Player;

import java.util.List;

public record PlayerTransfers(
        Long playerId,
        String playerName,
        String playerLogoUrl,

        List<PlayerTransferItem> playerTransfers
) {

    public static PlayerTransfers create(Player player, List<PlayerTransferItem> playerTransfers) {
        return new PlayerTransfers(
                player.getId(),
                player.getDisplayName(),
                "https://media.api-sports.io/football/players/" + player.getApiFootballId() + ".png",

                playerTransfers
        );
    }






}
