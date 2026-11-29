package com.dhoon.transfertracker.internal.team.sync.service.impl;

import com.dhoon.transfertracker.external.football.dto.response.ApiFootballTeamResponse;
import com.dhoon.transfertracker.internal.team.domain.LeagueCode;
import com.dhoon.transfertracker.internal.team.domain.TeamCollectionLeague;
import com.dhoon.transfertracker.internal.team.domain.Team;
import com.dhoon.transfertracker.internal.team.query.dto.response.record.TeamItemResponseDto;
import com.dhoon.transfertracker.internal.team.repository.TeamRepository;
import com.dhoon.transfertracker.internal.team.sync.dto.record.TeamSyncData;
import com.dhoon.transfertracker.internal.team.sync.dto.response.TeamSaveResponseDto;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;

@RequiredArgsConstructor
@Slf4j
@Transactional
@Service
public class TeamSyncTxService {

    private final TeamRepository teamRepository;


    public TeamSaveResponseDto getOrCreateTeamResponse(TeamSyncData teamSyncData) {
        Long teamApiId = teamSyncData.teamApiId();
        String teamName = teamSyncData.teamName();

        Team team = teamRepository.findByApiFootballId(teamApiId)
                .orElseGet(() -> teamRepository.save(
                        Team.createTeam(
                                teamName,
                                teamApiId
                        )
                ));

        return TeamSaveResponseDto.of(team);
    }







    public TeamItemResponseDto getOrCreateTeamAndAssignLeagueResponse(JsonNode teamData, LeagueCode leagueCode) {
        TeamItemResponseDto responseDto = getOrCreateTeamAndAssignLeague(teamData, leagueCode);

        return responseDto;
    }




    private TeamItemResponseDto getOrCreateTeamAndAssignLeague(JsonNode teamData, LeagueCode leagueCode) {
        Team team = getOrCreateTeam(teamData);

        if (leagueCode.isDomesticLeague()) {
            team.assignTeamLeague(leagueCode);
        }

        return TeamItemResponseDto.of(team);
    }

    private Team getOrCreateTeam(JsonNode teamData) {
        long teamApiId = teamData.get("id").asLong();

        // 이미 존재하면 예외를 발생시켜야할까? 그냥 넘어가나 ? 로그찍고 넘어가야하나?


        return teamRepository.findByApiFootballId(teamApiId)
                .orElseGet(() -> teamRepository.save(
                        Team.createTeam(
                                teamData.get("name").asString(),
                                teamData.get("id").asLong()
                        )
                ));
    }


    // ========================================= //
    public void syncCollectionTeam(
            JsonNode teamData,
            LeagueCode domesticLeague,
            TeamCollectionLeague collectionLeague
    ) {

        Team team = getOrCreateTeam(teamData);

        String country = teamData.path("country").isTextual()
                ? teamData.path("country").asText()
                : null;

        Boolean national = teamData.path("national").isBoolean()
                ? teamData.path("national").asBoolean()
                : null;

        team.updateTeamMetadata(country, national);

        if (domesticLeague != null
                && domesticLeague.isDomesticLeague()
                && Boolean.FALSE.equals(national)) {

            team.assignTeamLeague(domesticLeague);
        }

        if (collectionLeague != null && Boolean.FALSE.equals(national)) {
            team.assignCollectionLeague(collectionLeague);
        }
    }

}
