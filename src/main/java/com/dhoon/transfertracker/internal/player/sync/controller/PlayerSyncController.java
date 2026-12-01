package com.dhoon.transfertracker.internal.player.sync.controller;

import com.dhoon.transfertracker.internal.player.sync.dto.record.PlayerSaveResponse;
import com.dhoon.transfertracker.internal.player.sync.dto.response.PlayerSaveResponseDto;
import com.dhoon.transfertracker.internal.player.sync.service.impl.PlayerSyncOrchestrationService;
import jakarta.validation.constraints.Positive;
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
@RequestMapping("/api/admin/sync/players")
public class PlayerSyncController {

    private final PlayerSyncOrchestrationService playerSyncOrchestrationService;

    @PostMapping("/{playerApiId}")
    public ResponseEntity<PlayerSaveResponse> savePlayer(@Positive @PathVariable Long playerApiId) {
        PlayerSaveResponse response = playerSyncOrchestrationService.syncPlayer(playerApiId);

        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

}
