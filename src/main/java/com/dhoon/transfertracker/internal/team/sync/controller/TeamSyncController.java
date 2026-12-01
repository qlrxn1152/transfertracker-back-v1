package com.dhoon.transfertracker.internal.team.sync.controller;

import com.dhoon.transfertracker.internal.team.domain.LeagueCode;
import com.dhoon.transfertracker.internal.team.sync.dto.response.LeagueTeamsResponseDto;
import com.dhoon.transfertracker.internal.team.sync.dto.response.TeamSaveResponseDto;
import com.dhoon.transfertracker.internal.team.sync.service.impl.TeamSyncOrchestrationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Slf4j
@RequiredArgsConstructor
@RequestMapping("/api/admin/sync/teams")
public class TeamSyncController {

    private final TeamSyncOrchestrationService teamSyncOrchestrationService;

    @PostMapping("/{teamApiId}")
    public ResponseEntity<TeamSaveResponseDto> saveTeam(@PathVariable Long teamApiId) {
        TeamSaveResponseDto response = teamSyncOrchestrationService.syncTeam(teamApiId);

        return ResponseEntity.ok(response);
    }


    @PostMapping("/league/{leagueCode}/season/{season}")
    public ResponseEntity<LeagueTeamsResponseDto> syncLeagueTeams(@PathVariable LeagueCode leagueCode, @PathVariable Integer season) {
        LeagueTeamsResponseDto response = teamSyncOrchestrationService.syncLeagueTeams(leagueCode, season);

        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

}
