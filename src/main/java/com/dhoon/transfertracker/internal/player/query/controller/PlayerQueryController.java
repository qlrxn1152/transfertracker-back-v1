package com.dhoon.transfertracker.internal.player.query.controller;

import com.dhoon.transfertracker.internal.player.query.dto.record.PlayerItemResponse;
import com.dhoon.transfertracker.internal.player.query.dto.record.PlayersResponse;
import com.dhoon.transfertracker.internal.player.query.dto.response.PlayerItemResponseDto;
import com.dhoon.transfertracker.internal.player.query.dto.response.PlayersResponseDto;
import com.dhoon.transfertracker.internal.player.query.service.impl.PlayerQueryOrchestrationService;
import com.dhoon.transfertracker.internal.team.domain.LeagueCode;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/players")
public class PlayerQueryController {

    private final PlayerQueryOrchestrationService playerQueryOrchestrationService;

    @GetMapping("/{playerId}")
    public ResponseEntity<PlayerItemResponse> getPlayer(@PathVariable @Positive Long playerId) {
        PlayerItemResponse response = playerQueryOrchestrationService.getPlayer(playerId);

        return ResponseEntity.ok(response);
    }

    @GetMapping
    public ResponseEntity<PlayersResponse> getPlayers(
            @Min(0) @RequestParam(defaultValue = "0") int page,
            @Size(max = 30) @RequestParam(defaultValue = "") String keyWord,
            @RequestParam(required = false) LeagueCode leagueCode,
            @Positive @RequestParam(required = false) Long teamId
    ) {
        PlayersResponse response = playerQueryOrchestrationService.getPlayers(page, keyWord, leagueCode, teamId);

        return ResponseEntity.ok(response);
    }



}
