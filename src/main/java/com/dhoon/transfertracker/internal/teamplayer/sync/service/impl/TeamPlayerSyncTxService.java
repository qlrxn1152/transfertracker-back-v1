package com.dhoon.transfertracker.internal.teamplayer.sync.service.impl;

import com.dhoon.transfertracker.internal.player.domain.Player;
import com.dhoon.transfertracker.internal.player.repository.PlayerRepository;
import com.dhoon.transfertracker.internal.team.domain.Team;
import com.dhoon.transfertracker.internal.team.repository.TeamRepository;
import com.dhoon.transfertracker.internal.teamplayer.domain.TeamPlayer;
import com.dhoon.transfertracker.internal.teamplayer.repository.TeamPlayerRepository;
import com.dhoon.transfertracker.internal.teamplayer.sync.dto.response.TeamPlayerSaveResponseDto;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;

@Slf4j
@RequiredArgsConstructor
@Service
@Transactional
public class TeamPlayerSyncTxService {

    private final TeamPlayerRepository teamPlayerRepository;
    private final TeamRepository teamRepository;
    private final PlayerRepository playerRepository;

    public TeamPlayerSaveResponseDto getOrCreateTeamPlayerResponse(JsonNode playerData, JsonNode teamData) {
        Team team = getOrCreateTeam(teamData);

        if (Boolean.TRUE.equals(team.getNational())) {
            throw new IllegalArgumentException(
                    "국가대표팀은 클럽 소속팀으로 배정할 수 없습니다."
            );
        }

        Player player = getOrCreatePlayer(playerData);
        TeamPlayer teamPlayer = getOrCreateTeamPlayer(player, team);

        return TeamPlayerSaveResponseDto.of(teamPlayer);
    }



    public void saveNationalTeamPlayer(JsonNode playerData) {
        getOrCreatePlayer(playerData);
    }









    // ========================================= //

    private TeamPlayer getOrCreateTeamPlayer(Player player, Team team) {
        return teamPlayerRepository.findByPlayerIdAndTeamId(player.getId(), team.getId())
                .or(() -> teamPlayerRepository.findByPlayerId(player.getId())
                        .map(teamPlayer -> {
                            teamPlayer.changeTeam(team);
                            return teamPlayer;
                        }))
                .orElseGet(() -> teamPlayerRepository.save(TeamPlayer.createTeamPlayer(team, player)));
    }

    private Player getOrCreatePlayer(JsonNode playerData) {
        long playerApiId = playerData.get("id").asLong();

        Player player = playerRepository.findByApiFootballId(playerApiId)
                .orElseGet(() -> playerRepository.save(
                        Player.createPlayer(
                                playerData.get("name").asString(),
                                playerData.get("id").asLong()
                        ))
                );
        String fullName = com.dhoon.transfertracker.internal.mapping.EntityAliasGenerator.fullName(
                com.dhoon.transfertracker.internal.mapping.EntityAliasGenerator.text(playerData, "firstname"),
                com.dhoon.transfertracker.internal.mapping.EntityAliasGenerator.text(playerData, "lastname"));
        playerRepository.registerAliases(player, player.getPlayerName(), player.getPlayerNameKo(),
                playerData.get("name").asString(), fullName,
                com.dhoon.transfertracker.internal.mapping.EntityAliasGenerator.shortDisplayName(player.getPlayerName(), fullName));
        return player;
    }

    private Team getOrCreateTeam(JsonNode teamData) {
        long teamApiId = teamData.get("id").asLong();

        Team team = teamRepository.findByApiFootballId(teamApiId)
                .orElseGet(() -> teamRepository.save(
                        Team.createTeam(
                                teamData.get("name").asString(),
                                teamData.get("id").asLong()
                        )
                ));
        teamRepository.registerAliases(team, team.getTeamName(), team.getTeamNameKo(), teamData.get("name").asString());
        return team;
    }

}
