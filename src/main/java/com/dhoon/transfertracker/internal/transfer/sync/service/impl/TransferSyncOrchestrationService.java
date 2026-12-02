package com.dhoon.transfertracker.internal.transfer.sync.service.impl;

import com.dhoon.transfertracker.external.football.client.ApiFootballHttpClient;
import com.dhoon.transfertracker.external.football.dto.response.ApiFootballPlayerTransfersResponse;
import com.dhoon.transfertracker.internal.player.exception.InvalidPlayerApiIdException;
import com.dhoon.transfertracker.internal.transfer.sync.dto.record.PlayerTransferSyncData;
import com.dhoon.transfertracker.internal.transfer.sync.dto.record.PlayerTransferTeamSyncData;
import com.dhoon.transfertracker.internal.transfer.sync.dto.record.PlayerTransfers;
import com.dhoon.transfertracker.internal.transfer.sync.dto.record.TransferPlayerSyncData;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.NonNull;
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














    /*
    public TeamTransfersSaveResponseDto syncTeamTransfers(Long teamApiId) {
        JsonNode responses = fetchTeamTransfers(teamApiId);

        return saveTeamTransfers(teamApiId, responses);
    }


    public JsonNode fetchTeamTransfers(Long teamApiId) {
        return callExternalTeamTransferApiAndReturnResponse(teamApiId);
    }

    public TeamTransfersSaveResponseDto saveTeamTransfers(
            Long teamApiId,
            JsonNode responses
    ) {

        String teamName = txService.getDisplayTeamName(teamApiId);

        List<PlayerTransfersResponseDto> successesPlayerTransfers =
                new ArrayList<>();

        Set<Long> failedPlayerIds = new HashSet<>();

        int totalPlayerCount = responses.size();

        syncTeamPlayerTransfers(
                teamApiId,
                responses,
                successesPlayerTransfers,
                failedPlayerIds
        );

        return TeamTransfersSaveResponseDto.of(
                teamName,
                successesPlayerTransfers,
                failedPlayerIds,
                totalPlayerCount
        );
    }


    // ====================== //
    private JsonNode callExternalTeamTransferApiAndReturnResponse(Long teamApiId) {

        JsonNode node = apiFootballHttpClient.callExternalTeamTransfersApi(teamApiId);

        if (node == null
                || !node.isObject()
                || !node.has("errors")
                || !node.path("errors").isEmpty()) {

            throw new InvalidExternalApiResponseException();
        }

        JsonNode responses = node.get("response");

        if (responses == null || !responses.isArray()) {
            throw new InvalidExternalApiResponseException();
        }

        return responses;
    }



    private void syncTeamPlayerTransfers(Long teamApiId, JsonNode responses, List<PlayerTransfersResponseDto> successesPlayerTransfers, Set<Long> failedPlayerIds) {
        // playerTransfer -> 1명의 선수의 이적 데이터.
        responses.forEach(playerTransfer -> {

            Long playerApiId = null;

            try {
                playerApiId = validatePlayerJsonNodeAndExtractPlayerApiId(playerTransfer);

                validatePlayerTransfers(playerTransfer);

                JsonNode playerData = playerTransfer.get("player");
                JsonNode transferData = playerTransfer.get("transfers");

                successesPlayerTransfers.add(txService.syncPlayerTransfers(playerData, transferData));
            }
            catch (InvalidPlayerTransferDataException e) {
                if (playerApiId != null) {
                    failedPlayerIds.add(playerApiId);
                }

                log.warn(
                        "외부 Football API 응답데이터 형식 오류로 인한 선수 이적 동기화 실패. teamApiId={}, playerApiId={}",
                        teamApiId,
                        playerApiId,
                        e
                );
            }
            catch (DateTimeParseException e) {
                if (playerApiId != null) {
                    failedPlayerIds.add(playerApiId);
                }


                log.warn(
                        "선수 이적 동기화 실패. teamApiId={}, playerApiId={}",
                        teamApiId,
                        playerApiId,
                        e
                );
            }
            catch (DataAccessResourceFailureException e) {
                log.error(
                        "DB 접근 장애로 팀 동기화 중단. teamApiId={}, playerApiId={}",
                        teamApiId,
                        playerApiId,
                        e
                );

                throw e;
            }

        });
    }




    private void validatePlayerTransfers(JsonNode playerTransfer) {
        JsonNode transfers = playerTransfer.get("transfers");

        if (transfers == null || !transfers.isArray()) {
            throw new InvalidPlayerTransferDataException();
        }
    }

    private void validatePlayerData(JsonNode playerTransfer) {
        JsonNode player = playerTransfer.get("player");

        if (player == null || !player.isObject()) {
            throw new InvalidPlayerTransferDataException();
        }

        JsonNode id = player.get("id");

        if (id == null
                || !id.isIntegralNumber()
                || !id.canConvertToLong()
                || id.asLong() <= 0) {
            throw new InvalidPlayerTransferDataException();
        }
    }

    private void validateExternalPlayerTransferResponse(JsonNode playerTransfer) {
        if (playerTransfer == null || !playerTransfer.isObject()) {
            throw new InvalidPlayerTransferDataException();
        }
    }

    private Long validatePlayerJsonNodeAndExtractPlayerApiId(JsonNode playerTransfer) {
        validateExternalPlayerTransferResponse(playerTransfer);
        validatePlayerData(playerTransfer);

        return playerTransfer.get("player").get("id").asLong();
    }
     */


}
