package com.dhoon.transfertracker.etc.standing.dto.record;

import java.util.List;

public record LeagueStandingGroupResponse(
        String groupName,
        List<LeagueStandingResponse> standings
) {
}