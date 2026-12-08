package com.dhoon.transfertracker.internal.team.sync.service.impl;

import com.dhoon.transfertracker.internal.team.domain.LeagueCode;
import com.dhoon.transfertracker.internal.team.domain.Team;
import com.dhoon.transfertracker.internal.team.query.dto.response.old.TeamItemResponseDto;
import com.dhoon.transfertracker.internal.team.repository.TeamRepository;
import com.dhoon.transfertracker.internal.team.sync.dto.record.TeamSyncData;
import com.dhoon.transfertracker.internal.team.sync.dto.response.TeamSaveResponseDto;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

@RequiredArgsConstructor
@Slf4j
@Transactional
@Service
public class TeamSyncTxService {

    private final TeamRepository teamRepository;


    public TeamSaveResponseDto getOrCreateTeamResponse(TeamSyncData teamSyncData) {
        Team team = getOrCreateTeam(teamSyncData);

        return TeamSaveResponseDto.of(team);
    }



    public List<TeamItemResponseDto> getOrCreateTeamAndAssignLeagueResponse(List<TeamSyncData> teamSyncDatas, LeagueCode leagueCode) {

        List<TeamItemResponseDto> responses = new ArrayList<>();

        teamSyncDatas.forEach(teamSyncData -> {
            Team team = getOrCreateTeam(teamSyncData);

            team.assignTeamLeague(leagueCode);

            responses.add(TeamItemResponseDto.of(team));
        });

        return responses;
    }


    private Team getOrCreateTeam(TeamSyncData teamSyncData) {

        Long teamApiId = teamSyncData.teamApiId();
        String teamName = teamSyncData.teamName();

        Team team = teamRepository.findByApiFootballId(teamApiId)
                .orElseGet(() -> teamRepository.save(
                        Team.createTeam(
                                teamName,
                                teamApiId
                        )
                ));
        teamRepository.registerAliases(team, team.getTeamName(), team.getTeamNameKo(), teamName);
        return team;
    }







}
