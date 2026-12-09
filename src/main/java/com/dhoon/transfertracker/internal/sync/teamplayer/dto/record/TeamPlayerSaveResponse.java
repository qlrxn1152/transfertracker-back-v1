package com.dhoon.transfertracker.internal.sync.teamplayer.dto.record;

import com.dhoon.transfertracker.internal.teamplayer.domain.TeamPlayer;

public record TeamPlayerSaveResponse(
        Long playerId,
        String playerName,
        Long teamId,
        String teamName
) {
    public static TeamPlayerSaveResponse create(TeamPlayer teamPlayer) {
        return new TeamPlayerSaveResponse(
                teamPlayer.getPlayer().getId(),
                teamPlayer.getPlayer().getDisplayName(),

                teamPlayer.getTeam().getId(),
                teamPlayer.getTeam().getDisplayName()
        );
    }
}
