package com.dhoon.transfertracker.internal.sync.transfer.controller;

import com.dhoon.transfertracker.internal.sync.transfer.dto.record.PlayerTransfers;
import com.dhoon.transfertracker.internal.sync.transfer.service.impl.TransferSyncOrchestrationService;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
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



}
