package com.dhoon.transfertracker.internal.teamplayer.query.dto.response;

import java.util.List;

public record TeamPlayersResponse(List<TeamPlayerItemResponse> teamPlayers, long teamPlayerCount) {

    public static TeamPlayersResponse of(List<TeamPlayerItemResponse> teamPlayers) {
        return new TeamPlayersResponse(teamPlayers, teamPlayers.size());
    }
}
