package com.dhoon.transfertracker.internal.teamplayer.query.dto.record;

import java.util.List;

public record TeamPlayersResponse(List<TeamPlayerItemResponse> teamPlayers, long teamPlayerCount) {

    public static TeamPlayersResponse create(List<TeamPlayerItemResponse> teamPlayers) {
        return new TeamPlayersResponse(teamPlayers, teamPlayers.size());
    }
}
