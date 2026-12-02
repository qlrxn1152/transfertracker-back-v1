package com.dhoon.transfertracker.internal.transfer.sync.controller;

import com.dhoon.transfertracker.internal.transfer.sync.dto.record.PlayerTransfers;
import com.dhoon.transfertracker.internal.transfer.sync.dto.response.TeamTransfersSaveResponseDto;
import com.dhoon.transfertracker.internal.transfer.sync.service.impl.TransferSyncOrchestrationService;
import com.dhoon.transfertracker.internal.transfer.query.dto.response.PlayerTransfersResponseDto;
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
@RequestMapping("/api/admin/sync/transfers")
public class TransferSyncController {

    private final TransferSyncOrchestrationService transferSyncOrchestrationService;

    @PostMapping("/{playerApiId}")
    public ResponseEntity<PlayerTransfers> savePlayerTransfer(@Positive @PathVariable Long playerApiId) {
        PlayerTransfers response = transferSyncOrchestrationService.syncPlayerTransfers(playerApiId);

        return ResponseEntity.ok(response);
    }

//    @PostMapping("/external/api/transfers/team/{teamApiId}")
//    public ResponseEntity<TeamTransfersSaveResponseDto> saveTeamTransfers(@PathVariable Long teamApiId) {
//        TeamTransfersSaveResponseDto response = transferSyncOrchestrationService.syncTeamTransfers(teamApiId);
//
//        return ResponseEntity.status(HttpStatus.CREATED).body(response);
//    }


}
