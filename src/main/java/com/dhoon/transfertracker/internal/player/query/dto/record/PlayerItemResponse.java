package com.dhoon.transfertracker.internal.player.query.dto.record;

import com.dhoon.transfertracker.internal.player.domain.Player;
import com.dhoon.transfertracker.internal.team.domain.Team;
import com.dhoon.transfertracker.internal.team.query.dto.response.record.TeamSummaryResponseDto;
import com.dhoon.transfertracker.internal.teamplayer.domain.TeamPlayer;

public record PlayerItemResponse(
        Long playerId,
        String playerName,
        String playerPhotoUrl,
        TeamSummaryResponseDto team
) {

    public static PlayerItemResponse fromTeamPlayer(TeamPlayer teamPlayer) {
        Player player = teamPlayer.getPlayer();
        Team team = teamPlayer.getTeam();

        return create(player, TeamSummaryResponseDto.createResponse(team));
    }

    public static PlayerItemResponse fromPlayer(Player player) {
        return create(player, null);
    }







    private static PlayerItemResponse create(Player player, TeamSummaryResponseDto team) {
        return new PlayerItemResponse(
                player.getId(),
                player.getDisplayName(),
                "https://media.api-sports.io/football/players/" + player.getApiFootballId() + ".png",

                team
        );
    }

}
