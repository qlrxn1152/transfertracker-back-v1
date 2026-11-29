package com.dhoon.transfertracker.internal.team.sync.service.impl;

import com.dhoon.transfertracker.external.football.client.ApiFootballHttpClient;
import com.dhoon.transfertracker.external.football.dto.response.ApiFootballTeamResponse;
import com.dhoon.transfertracker.external.football.exception.InvalidApiFootballResponseException;
import com.dhoon.transfertracker.internal.team.domain.LeagueCode;
import com.dhoon.transfertracker.internal.team.exception.InvalidTeamApiIdException;
import com.dhoon.transfertracker.internal.team.query.dto.response.record.TeamItemResponseDto;
import com.dhoon.transfertracker.internal.team.sync.dto.record.TeamSyncData;
import com.dhoon.transfertracker.internal.team.sync.dto.response.LeagueTeamsResponseDto;
import com.dhoon.transfertracker.internal.team.sync.dto.response.TeamSaveResponseDto;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;

import java.util.ArrayList;
import java.util.List;

@Slf4j
@RequiredArgsConstructor
@Service
public class TeamSyncOrchestrationService {

    private final TeamSyncTxService txService;
    private final ApiFootballHttpClient apiFootballHttpClient;


    /**
     * 외부 API 를 호출해서, 해당 팀 데이터를 DB 에 저장하는 작업.
     * @param teamApiId -> 외부 API ID
     */
    public TeamSaveResponseDto syncTeam(Long teamApiId) {
        if ( teamApiId == null || teamApiId <= 0 ) {
            throw new InvalidTeamApiIdException();
        }

        // TeamData 에 대한 검증 -> httpClient 에서 진행
        ApiFootballTeamResponse.TeamData teamData = apiFootballHttpClient.callExternalTeamApi(teamApiId);

        if (!teamApiId.equals(teamData.id())) {
            throw new InvalidApiFootballResponseException();
        }

        // teamApiId, teamName
        return txService.getOrCreateTeamResponse(new TeamSyncData(teamData.id(), teamData.name()));
    }

    /**
     * 외부 API를 호출해서, 해당 리그에 해당 시즌에 속했던 팀들을 가지고 오고, 해당 팀들을 리그에 배치합니다.
     * @param leagueCode -> ENUM
     */
    public LeagueTeamsResponseDto syncLeagueTeams(LeagueCode leagueCode, Integer season) {
        JsonNode node = apiFootballHttpClient.callExternalLeagueTeamsApi(leagueCode, season);

        List<TeamItemResponseDto> teams = new ArrayList<>();

        node.get("response")
                .forEach(responseData -> {
                    JsonNode teamData = responseData.get("team");
                    teams.add(txService.getOrCreateTeamAndAssignLeagueResponse(teamData, leagueCode));
                });

        return LeagueTeamsResponseDto.of(leagueCode, teams);
    }

}
