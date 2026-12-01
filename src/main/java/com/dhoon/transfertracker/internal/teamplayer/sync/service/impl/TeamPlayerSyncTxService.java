package com.dhoon.transfertracker.internal.teamplayer.sync.service.impl;

import com.dhoon.transfertracker.internal.player.domain.Player;
import com.dhoon.transfertracker.internal.player.repository.PlayerRepository;
import com.dhoon.transfertracker.internal.player.sync.dto.PlayerSyncData;
import com.dhoon.transfertracker.internal.team.domain.Team;
import com.dhoon.transfertracker.internal.team.repository.TeamRepository;
import com.dhoon.transfertracker.internal.team.sync.dto.record.TeamSyncData;
import com.dhoon.transfertracker.internal.teamplayer.domain.TeamPlayer;
import com.dhoon.transfertracker.internal.teamplayer.exception.NationalTeamAssignmentException;
import com.dhoon.transfertracker.internal.teamplayer.repository.TeamPlayerRepository;
import com.dhoon.transfertracker.internal.teamplayer.sync.dto.record.TeamPlayerSaveResponse;
import com.dhoon.transfertracker.internal.teamplayer.sync.dto.record.TeamPlayersSaveResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Slf4j
@RequiredArgsConstructor
@Service
@Transactional
public class TeamPlayerSyncTxService {

    private final TeamPlayerRepository teamPlayerRepository;
    private final TeamRepository teamRepository;
    private final PlayerRepository playerRepository;

    // 팀단위로 선수들 동기화
    public TeamPlayersSaveResponse saveTeamPlayers(TeamSyncData teamSyncData, List<PlayerSyncData> playerSyncDatas) {
        Team team = getOrCreateTeam(teamSyncData);

        if (Boolean.TRUE.equals(team.getNational())) {
            throw new NationalTeamAssignmentException();
        }

        List<TeamPlayerSaveResponse> teamPlayers = playerSyncDatas.stream()
                .map(playerSyncData -> {
                    Player player = getOrCreatePlayer(playerSyncData);
                    TeamPlayer teamPlayer = assignTeamPlayer(player, team); // 나중에 1:N 관계로 바뀔수도있으니까..

                    return TeamPlayerSaveResponse.create(teamPlayer);
                })
                .toList();

        return TeamPlayersSaveResponse.create(teamPlayers);
    }



    private Team getOrCreateTeam(TeamSyncData teamSyncData) {
        Team team = teamRepository.findByApiFootballId(teamSyncData.teamApiId())
                .orElseGet(() -> teamRepository.save(
                        Team.createTeam(
                                teamSyncData.teamName(),
                                teamSyncData.teamApiId()
                        )
                ));

        saveTeamAliases(teamSyncData, team);

        return team;
    }

    private Player getOrCreatePlayer(PlayerSyncData playerSyncData) {
        Player player = playerRepository.findByApiFootballId(playerSyncData.apiFootballId())
                .orElseGet(() -> playerRepository.save(
                        Player.createPlayer(
                                playerSyncData.playerName(),
                                playerSyncData.apiFootballId()
                        )
                ));

        savePlayerAliases(playerSyncData, player);

        return player;
    }



    private TeamPlayer assignTeamPlayer(Player player, Team team) {
        return teamPlayerRepository.findByPlayerId(player.getId())
                .map(teamPlayer -> {
                    teamPlayer.changeTeam(team);
                    return teamPlayer;
                })
                .orElseGet(() -> teamPlayerRepository.save(TeamPlayer.createTeamPlayer(team, player)));
    }






    private void saveTeamAliases(TeamSyncData teamSyncData, Team team) {
        teamRepository.registerAliases(
                team,
                team.getTeamName(),
                team.getTeamNameKo(),
                teamSyncData.teamName()
        );
    }


    private void savePlayerAliases(PlayerSyncData playerSyncData, Player player) {
        playerRepository.registerAliases(
                player,
                player.getPlayerName(),
                player.getPlayerNameKo(),
                playerSyncData.playerName()
        );
    }

}
