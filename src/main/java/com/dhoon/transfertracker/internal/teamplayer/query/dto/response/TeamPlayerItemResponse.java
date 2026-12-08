package com.dhoon.transfertracker.internal.teamplayer.query.dto.response;

import com.dhoon.transfertracker.internal.player.domain.Player;
import com.dhoon.transfertracker.internal.teamplayer.domain.TeamPlayer;

public record TeamPlayerItemResponse(Long playerId, String playerName, String photoUrl) {

    public static TeamPlayerItemResponse of(TeamPlayer teamPlayer) {
        Player player = teamPlayer.getPlayer();

        return new TeamPlayerItemResponse(
                player.getId(),
                player.getDisplayName(),
                "https://media.api-sports.io/football/players/" + player.getApiFootballId() + ".png"
        );
    }
}
