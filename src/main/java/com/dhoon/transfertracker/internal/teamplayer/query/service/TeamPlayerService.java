package com.dhoon.transfertracker.internal.teamplayer.query.service;

import com.dhoon.transfertracker.internal.teamplayer.query.dto.record.TeamPlayersResponse;
import com.dhoon.transfertracker.internal.teamplayer.query.dto.response.TeamPlayersResponseDto;

public interface TeamPlayerService {

    TeamPlayersResponse getTeamPlayers(Long teamId);
}
