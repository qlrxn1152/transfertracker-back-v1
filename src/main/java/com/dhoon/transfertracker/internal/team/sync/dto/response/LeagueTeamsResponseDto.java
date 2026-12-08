package com.dhoon.transfertracker.internal.team.sync.dto.response;

import com.dhoon.transfertracker.internal.team.domain.LeagueCode;
import com.dhoon.transfertracker.internal.team.query.dto.response.TeamItemResponse;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.util.List;

@Getter
@AllArgsConstructor(access = AccessLevel.PRIVATE)
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class LeagueTeamsResponseDto {
    private LeagueCode leagueCode;
    private List<TeamItemResponse> teams;

    public static LeagueTeamsResponseDto of(LeagueCode leagueCode, List<TeamItemResponse> teams) {
        return new LeagueTeamsResponseDto(leagueCode, teams);
    }
}