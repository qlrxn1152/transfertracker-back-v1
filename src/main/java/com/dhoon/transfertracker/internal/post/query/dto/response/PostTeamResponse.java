package com.dhoon.transfertracker.internal.post.query.dto.response;

import com.dhoon.transfertracker.internal.team.domain.Team;

public record PostTeamResponse(
        Long teamId,
        String teamName,
        String teamNameKo
) {

    public static PostTeamResponse create(Team team) {
        return new PostTeamResponse(
                team.getId(),
                team.getTeamName(),
                team.getTeamNameKo()
        );
    }
}