package com.dhoon.transfertracker.internal.teamplayer.sync.service.impl;

import com.dhoon.transfertracker.external.football.client.ApiFootballHttpClient;
import com.dhoon.transfertracker.external.football.dto.response.ApiFootballTeamPlayerResponse;
import com.dhoon.transfertracker.internal.player.sync.dto.PlayerSyncData;
import com.dhoon.transfertracker.internal.team.exception.InvalidTeamApiIdException;
import com.dhoon.transfertracker.internal.team.sync.dto.record.TeamSyncData;
import com.dhoon.transfertracker.internal.teamplayer.sync.dto.record.TeamPlayersSaveResponse;
import com.dhoon.transfertracker.internal.teamplayer.sync.dto.response.TeamPlayerSaveResponseDto;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;

@Slf4j
@RequiredArgsConstructor
@Service
public class TeamPlayerSyncOrchestrationService {

    private final TeamPlayerSyncTxService txService;
    private final ApiFootballHttpClient footballHttpClient;

    public TeamPlayersSaveResponse syncTeamPlayers(Long teamApiId) {
        validateTeamApiId(teamApiId);

        ApiFootballTeamPlayerResponse.ResponseItem root = footballHttpClient.callExternalTeamSquadApi(teamApiId);

        TeamSyncData teamSyncData = createTeamSyncData(root);
        List<PlayerSyncData> playerSyncDatas = createPlayersSyncData(root);

        return txService.saveTeamPlayers(teamSyncData, playerSyncDatas);
    }




    private static void validateTeamApiId(Long teamApiId) {
        if (teamApiId == null || teamApiId <= 0L) {
            throw new InvalidTeamApiIdException();
        }
    }


    private List<PlayerSyncData> createPlayersSyncData(ApiFootballTeamPlayerResponse.ResponseItem root) {
        return root.players()
                .stream()
                .map(playerData -> new PlayerSyncData(playerData.id(), playerData.name()))
                .toList();
    }

    private TeamSyncData createTeamSyncData(ApiFootballTeamPlayerResponse.ResponseItem root) {
        ApiFootballTeamPlayerResponse.TeamData teamData = root.team();
        return new TeamSyncData(teamData.id(), teamData.name());
    }






}