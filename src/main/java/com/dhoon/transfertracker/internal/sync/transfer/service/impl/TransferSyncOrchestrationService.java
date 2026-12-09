package com.dhoon.transfertracker.internal.sync.transfer.service.impl;

import com.dhoon.transfertracker.external.football.client.ApiFootballHttpClient;
import com.dhoon.transfertracker.external.football.dto.response.ApiFootballPlayerTransfersResponse;
import com.dhoon.transfertracker.internal.player.exception.InvalidPlayerApiIdException;
import com.dhoon.transfertracker.internal.sync.transfer.dto.record.PlayerTransferSyncData;
import com.dhoon.transfertracker.internal.sync.transfer.dto.record.PlayerTransfers;
import com.dhoon.transfertracker.internal.sync.transfer.dto.record.TransferPlayerSyncData;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;

@RequiredArgsConstructor
@Slf4j
@Service
public class TransferSyncOrchestrationService {

    private final TransferSyncTxService txService;
    private final ApiFootballHttpClient apiFootballHttpClient;



    /**
     * 외부 API 를 호출해서, 해당 선수의 이적 데이터를 DB 에 저장하는 작업.
     * @param playerApiId -> 외부 API ID
     */
    public PlayerTransfers syncPlayerTransfers(Long playerApiId) {
        validatePlayerApiId(playerApiId);

        ApiFootballPlayerTransfersResponse.ResponseItem response = apiFootballHttpClient.callExternalPlayerTransferApi(playerApiId);
        TransferPlayerSyncData transferPlayerSyncData = createSyncData(response);

        return txService.syncPlayerTransfers(transferPlayerSyncData);
    }


    private static void validatePlayerApiId(Long playerApiId) {
        if (playerApiId == null || playerApiId <= 0L) {
            throw new InvalidPlayerApiIdException();
        }
    }

    private TransferPlayerSyncData createSyncData(ApiFootballPlayerTransfersResponse.ResponseItem response) {
        ApiFootballPlayerTransfersResponse.PlayerData playerData = response.player();
        List<PlayerTransferSyncData> transfers = response.transfers()
                .stream()
                .map(PlayerTransferSyncData::create)
                .toList();


        return new TransferPlayerSyncData(playerData.id(), playerData.name(), transfers);
    }













}
