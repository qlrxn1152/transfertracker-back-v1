package com.dhoon.transfertracker.internal.sync.player.dto.record;

import com.dhoon.transfertracker.internal.player.domain.Player;

public record PlayerSaveResponse(
        Long playerId,
        Long playerApiId,
        String playerName
) {

    public static PlayerSaveResponse create(Player player) {
        return new PlayerSaveResponse(
                player.getId(),
                player.getApiFootballId(),
                player.getDisplayName()
        );
    }

}
