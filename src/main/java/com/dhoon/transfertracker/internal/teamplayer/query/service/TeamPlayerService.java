package com.dhoon.transfertracker.internal.teamplayer.query.service;

import com.dhoon.transfertracker.internal.teamplayer.query.dto.response.TeamPlayersResponse;

public interface TeamPlayerService {

    TeamPlayersResponse getTeamPlayers(Long teamId);
}
