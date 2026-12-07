package com.dhoon.transfertracker.internal.post.query.dto.response;

import com.dhoon.transfertracker.internal.player.domain.Player;

public record PostPlayerResponse(
        Long playerId,
        String playerName,
        String playerNameKo
) {

    public static PostPlayerResponse create(Player player) {
        return new PostPlayerResponse(
                player.getId(),
                player.getPlayerName(),
                player.getPlayerNameKo()
        );
    }
}