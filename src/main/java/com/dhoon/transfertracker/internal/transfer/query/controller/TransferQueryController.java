package com.dhoon.transfertracker.internal.transfer.query.controller;

import com.dhoon.transfertracker.internal.team.domain.LeagueCode;
import com.dhoon.transfertracker.internal.transfer.query.dto.record.AllTransfersDetails;
import com.dhoon.transfertracker.internal.transfer.query.dto.record.PlayerTransfers;
import com.dhoon.transfertracker.internal.transfer.query.dto.record.TransferDetail;
import com.dhoon.transfertracker.internal.transfer.query.dto.response.AllTransfersResponseDto;
import com.dhoon.transfertracker.internal.transfer.query.dto.response.PlayerTransfersResponseDto;
import com.dhoon.transfertracker.internal.transfer.query.dto.response.TransferDetailResponseDto;
import com.dhoon.transfertracker.internal.transfer.query.service.impl.TransferQueryOrchestrationService;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@Slf4j
@RequiredArgsConstructor
@RequestMapping("/api/transfers")
public class TransferQueryController {

    private final TransferQueryOrchestrationService transferQueryOrchestrationService;

    @GetMapping("/player/{playerId}")
    public ResponseEntity<PlayerTransfers> getPlayerTransfers(@Positive @PathVariable Long playerId) {
        PlayerTransfers response = transferQueryOrchestrationService.getPlayerTransfers(playerId);

        return ResponseEntity.ok(response);
    }

    @GetMapping("/{transferId}")
    public ResponseEntity<TransferDetail> getTransfer(@Positive @PathVariable Long transferId) {
        TransferDetail response = transferQueryOrchestrationService.getTransfer(transferId);

        return ResponseEntity.ok(response);
    }

    @GetMapping
    public ResponseEntity<AllTransfersDetails> getTransfers(
            @Min(0) @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "") String keyWord,
            @RequestParam(required = false) LeagueCode leagueCode,
            @Positive @RequestParam(required = false) Long teamId
    ) {
        AllTransfersDetails response = transferQueryOrchestrationService.getTransfers(page, keyWord, leagueCode, teamId);

        return ResponseEntity.ok(response);
    }

    @GetMapping("/team/{teamId}")
    public ResponseEntity<AllTransfersDetails> getTeamTransfers(
            @Positive @PathVariable Long teamId,
            @Min(0) @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "") String keyWord
    ) {
        AllTransfersDetails response = transferQueryOrchestrationService.getTeamTransfers(teamId, page, keyWord);

        return ResponseEntity.ok(response);
    }




}
