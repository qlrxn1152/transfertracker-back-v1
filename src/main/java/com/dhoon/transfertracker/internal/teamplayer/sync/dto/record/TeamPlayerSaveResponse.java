package com.dhoon.transfertracker.internal.teamplayer.sync.dto.record;

import com.dhoon.transfertracker.internal.teamplayer.domain.TeamPlayer;
import com.dhoon.transfertracker.internal.teamplayer.sync.dto.response.TeamPlayerSaveResponseDto;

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
