package com.dhoon.transfertracker.internal.teamplayer.query.controller;

import com.dhoon.transfertracker.internal.teamplayer.query.dto.record.TeamPlayersResponse;
import com.dhoon.transfertracker.internal.teamplayer.query.dto.response.TeamPlayersResponseDto;
import com.dhoon.transfertracker.internal.teamplayer.query.service.impl.TeamPlayerQueryOrchestrationService;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Slf4j
@RequiredArgsConstructor
@RequestMapping("/api/team-players")
public class TeamPlayerQueryController {

    private final TeamPlayerQueryOrchestrationService orchService;


    @GetMapping("/{teamId}")
    public ResponseEntity<TeamPlayersResponse> getTeamPlayers(@Positive @PathVariable Long teamId) {
        TeamPlayersResponse response = orchService.getTeamPlayers(teamId);

        return ResponseEntity.ok(response);
    }





}
