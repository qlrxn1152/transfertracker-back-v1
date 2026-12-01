package com.dhoon.transfertracker.internal.player.sync.service.impl;

import com.dhoon.transfertracker.external.football.client.ApiFootballHttpClient;
import com.dhoon.transfertracker.external.football.dto.response.ApiFootballPlayerResponse;
import com.dhoon.transfertracker.internal.mapping.EntityAliasGenerator;
import com.dhoon.transfertracker.internal.player.exception.InvalidPlayerApiIdException;
import com.dhoon.transfertracker.internal.player.sync.dto.PlayerSyncData;
import com.dhoon.transfertracker.internal.player.sync.dto.record.PlayerSaveResponse;
import com.dhoon.transfertracker.internal.player.sync.dto.response.PlayerSaveResponseDto;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

@Service
@Slf4j
@RequiredArgsConstructor
public class PlayerSyncOrchestrationService {

    private final PlayerSyncTxService txService;
    private final ApiFootballHttpClient footballClient;

    /**
     * API-Football에서 선수 정보를 조회하고 내부 DB에 동기화한다.
     *
     * <p>외부 API에서 선수 정보를 조회하고 필요한 데이터를 변환한 후,
     * 트랜잭션 서비스에 저장을 위임한다.
     * 동일한 API-Football ID의 선수가 존재하면 기존 정보를 반환하고,
     * 존재하지 않으면 신규 등록한다.</p>
     *
     * @param playerApiId API-Football 선수 식별자
     * @return 기존 또는 신규 등록된 선수 정보
     */
    public PlayerSaveResponse syncPlayer(Long playerApiId) {

        validatePlayerApiId(playerApiId);

        ApiFootballPlayerResponse.PlayerData playerData = footballClient.callExternalPlayerApi(playerApiId);

        PlayerSyncData playerSyncData = new PlayerSyncData(
                playerData.id(),
                playerData.name(),
                EntityAliasGenerator.fullName(
                        playerData.firstname(),
                        playerData.lastname()
                )
        );

        return txService.syncPlayer(playerSyncData);
    }


    private void validatePlayerApiId(Long playerApiId) {
        if (playerApiId == null || playerApiId <= 0) {
            throw new InvalidPlayerApiIdException();
        }
    }




}
