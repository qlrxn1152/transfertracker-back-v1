package com.dhoon.transfertracker.internal.teamplayer.query.service.impl;

import com.dhoon.transfertracker.internal.team.exception.NotFoundTeamException;
import com.dhoon.transfertracker.internal.team.repository.TeamRepository;
import com.dhoon.transfertracker.internal.teamplayer.query.dto.record.TeamPlayerItemResponse;
import com.dhoon.transfertracker.internal.teamplayer.query.dto.record.TeamPlayersResponse;
import com.dhoon.transfertracker.internal.teamplayer.query.dto.response.TeamPlayerItemResponseDto;
import com.dhoon.transfertracker.internal.teamplayer.query.dto.response.TeamPlayersResponseDto;
import com.dhoon.transfertracker.internal.teamplayer.repository.TeamPlayerRepository;
import com.dhoon.transfertracker.internal.teamplayer.query.service.TeamPlayerService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Slf4j
@Transactional(readOnly = true)
@RequiredArgsConstructor
@Service
public class TeamPlayerQueryTxService implements TeamPlayerService {

    private final TeamPlayerRepository teamPlayerRepository;
    private final TeamRepository teamRepository;

    @Override
    public TeamPlayersResponse getTeamPlayers(Long teamId) {
        if (!teamRepository.existsById(teamId)) {
            throw new NotFoundTeamException();
        }

        List<TeamPlayerItemResponse> teamPlayers = teamPlayerRepository.findAllByTeamIdWithPlayer(teamId)
                .stream()
                .map(TeamPlayerItemResponse::create)
                .toList();

        return TeamPlayersResponse.create(teamPlayers);
    }




}
