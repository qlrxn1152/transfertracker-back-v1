package com.dhoon.transfertracker.internal.team.query.dto.response;

import com.dhoon.transfertracker.internal.team.domain.LeagueCode;
import com.dhoon.transfertracker.internal.team.domain.Team;

public record TeamItemResponse(
        Long teamId,
        String teamName,
        String logoUrl,
        LeagueCode leagueCode
) {

    public static TeamItemResponse of(Team team) {
        return new TeamItemResponse(
                team.getId(),
                team.getDisplayName(),
                "https://media.api-sports.io/football/teams/" + team.getApiFootballId() + ".png",
                team.getLeagueCode()
        );
    }
}
