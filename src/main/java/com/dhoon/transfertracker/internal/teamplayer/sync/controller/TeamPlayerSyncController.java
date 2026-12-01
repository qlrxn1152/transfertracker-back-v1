package com.dhoon.transfertracker.internal.teamplayer.sync.controller;

import com.dhoon.transfertracker.internal.teamplayer.sync.dto.record.TeamPlayersSaveResponse;
import com.dhoon.transfertracker.internal.teamplayer.sync.dto.response.TeamPlayerSaveResponseDto;
import com.dhoon.transfertracker.internal.teamplayer.sync.dto.response.TeamPlayersSaveResponseDto;
import com.dhoon.transfertracker.internal.teamplayer.sync.service.impl.TeamPlayerSyncOrchestrationService;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@Slf4j
@RequiredArgsConstructor
@RequestMapping("/api/admin/sync/team-players")
public class TeamPlayerSyncController {

    private final TeamPlayerSyncOrchestrationService teamPlayerSyncOrchestrationService;

    @PostMapping("/{teamApiId}")
    public ResponseEntity<TeamPlayersSaveResponse> saveTeamPlayers(@Positive @PathVariable Long teamApiId) {
        TeamPlayersSaveResponse response = teamPlayerSyncOrchestrationService.syncTeamPlayers(teamApiId);

        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }
}
