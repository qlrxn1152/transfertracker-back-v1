package com.dhoon.transfertracker.internal.player.query.service.impl;

import com.dhoon.transfertracker.internal.player.domain.Player;
import com.dhoon.transfertracker.internal.player.query.dto.record.PlayerItemResponse;
import com.dhoon.transfertracker.internal.player.query.dto.record.PlayersResponse;
import com.dhoon.transfertracker.internal.player.query.dto.response.PlayerItemResponseDto;
import com.dhoon.transfertracker.internal.player.query.dto.response.PlayersResponseDto;
import com.dhoon.transfertracker.internal.player.exception.NotFoundPlayerException;
import com.dhoon.transfertracker.internal.player.repository.PlayerRepository;
import com.dhoon.transfertracker.internal.team.domain.LeagueCode;
import com.dhoon.transfertracker.internal.teamplayer.domain.TeamPlayer;
import com.dhoon.transfertracker.internal.teamplayer.repository.TeamPlayerRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
import org.springframework.data.domain.SliceImpl;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PlayerQueryTxService {

    private final PlayerRepository playerRepository;
    private final TeamPlayerRepository teamPlayerRepository;


    public PlayerItemResponse getPlayer(Long playerId) {

        return teamPlayerRepository.findByPlayerId(playerId)
                .map(PlayerItemResponse::fromTeamPlayer)
                .orElseGet(() -> {
                    Player player = playerRepository.findById(playerId).orElseThrow(NotFoundPlayerException::new);

                    return PlayerItemResponse.fromPlayer(player);
                });

    }

    public PlayersResponse getPlayers(Pageable pageable, String keyWord, LeagueCode leagueCode, Long teamId) {

        // 1. 검색 조건에 해당하는 선수 조회
        Slice<Player> players = playerRepository.findPlayers(keyWord, leagueCode, teamId, pageable);

        // 2. 검색 결과가 없다면 즉시 반환
        if (players.isEmpty()) {
            return PlayersResponse.create(players.map(PlayerItemResponse::fromPlayer));
        }

        // 3. 조회된 선수들의 ID 추출
        Set<Long> playerIds = players.getContent()
                .stream()
                .map(Player::getId)
                .collect(Collectors.toSet());

        // 4. 선수들의 소속 팀 정보 일괄 조회
        List<TeamPlayer> teamPlayers = teamPlayerRepository.findAllByPlayerIds(playerIds);

        // 5. 선수 ID를 기준으로 Map 생성
        Map<Long, TeamPlayer> teamPlayerMap = teamPlayers.stream()
                .collect(Collectors.toMap(
                        tp -> tp.getPlayer().getId(),
                        Function.identity()
                ));

        // 6. 소속 팀 존재 여부에 따라 DTO 변환
        Slice<PlayerItemResponse> responseSlice = players.map(player -> {

            TeamPlayer teamPlayer = teamPlayerMap.get(player.getId());

            if (teamPlayer != null) {
                return PlayerItemResponse.fromTeamPlayer(teamPlayer);
            }

            return PlayerItemResponse.fromPlayer(player);
        });

        // 7. 페이지네이션 정보를 포함한 응답 반환
        return PlayersResponse.create(responseSlice);

    }

}
