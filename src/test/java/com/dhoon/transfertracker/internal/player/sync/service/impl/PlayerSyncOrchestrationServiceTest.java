package com.dhoon.transfertracker.internal.player.sync.service.impl;

import com.dhoon.transfertracker.external.football.client.ApiFootballHttpClient;
import com.dhoon.transfertracker.external.football.dto.response.ApiFootballPlayerResponse;
import com.dhoon.transfertracker.external.football.exception.ApiFootballResponseException;
import com.dhoon.transfertracker.external.football.exception.InvalidApiFootballResponseException;
import com.dhoon.transfertracker.internal.player.exception.InvalidPlayerApiIdException;
import com.dhoon.transfertracker.internal.sync.player.dto.PlayerSyncData;
import com.dhoon.transfertracker.internal.sync.player.dto.record.PlayerSaveResponse;
import com.dhoon.transfertracker.internal.sync.player.service.impl.PlayerSyncOrchestrationService;
import com.dhoon.transfertracker.internal.sync.player.service.impl.PlayerSyncTxService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.InOrder;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.BDDMockito.*;

@ExtendWith(MockitoExtension.class)
class PlayerSyncOrchestrationServiceTest {

    @Mock
    private PlayerSyncTxService txService;

    @Mock
    private ApiFootballHttpClient footballClient;

    @InjectMocks
    private PlayerSyncOrchestrationService orchestrationService;


    @Test
    @DisplayName("외부 API에서 선수 정보를 조회하고 전체 이름을 생성하여 TxService에 동기화를 위임한다")
    void syncPlayer_success() {

        // given
        Long playerApiId = 1485L;

        ApiFootballPlayerResponse.PlayerData playerData =
                new ApiFootballPlayerResponse.PlayerData(
                        playerApiId,
                        "Bruno Fernandes",
                        "Bruno Miguel",
                        "Fernandes"
                );

        PlayerSyncData playerSyncData = new PlayerSyncData(
                playerApiId,
                "Bruno Fernandes",
                "Bruno Miguel Fernandes"
        );

        PlayerSaveResponse expected = new PlayerSaveResponse(
                1L,
                playerApiId,
                "Bruno Fernandes"
        );

        given(footballClient.callExternalPlayerApi(playerApiId))
                .willReturn(playerData);

        given(txService.syncPlayer(playerSyncData))
                .willReturn(expected);

        // when
        PlayerSaveResponse response =
                orchestrationService.syncPlayer(playerApiId);

        // then
        assertThat(response).isSameAs(expected);

        InOrder inOrder = inOrder(
                footballClient,
                txService
        );

        inOrder.verify(footballClient)
                .callExternalPlayerApi(playerApiId);

        inOrder.verify(txService)
                .syncPlayer(playerSyncData);

        verifyNoMoreInteractions(
                footballClient,
                txService
        );
    }


    @Test
    @DisplayName("외부 API에 전체 이름 정보가 없어도 정상적으로 선수 동기화를 수행한다")
    void syncPlayer_withoutFullName() {

        // given
        Long playerApiId = 1485L;

        ApiFootballPlayerResponse.PlayerData playerData =
                new ApiFootballPlayerResponse.PlayerData(
                        playerApiId,
                        "Bruno Fernandes",
                        null,
                        null
                );

        PlayerSyncData playerSyncData = new PlayerSyncData(
                playerApiId,
                "Bruno Fernandes",
                null
        );

        PlayerSaveResponse expected = new PlayerSaveResponse(
                1L,
                playerApiId,
                "Bruno Fernandes"
        );

        given(footballClient.callExternalPlayerApi(playerApiId))
                .willReturn(playerData);

        given(txService.syncPlayer(playerSyncData))
                .willReturn(expected);

        // when
        PlayerSaveResponse response =
                orchestrationService.syncPlayer(playerApiId);

        // then
        assertThat(response).isSameAs(expected);

        InOrder inOrder = inOrder(
                footballClient,
                txService
        );

        inOrder.verify(footballClient)
                .callExternalPlayerApi(playerApiId);

        inOrder.verify(txService)
                .syncPlayer(playerSyncData);

        verifyNoMoreInteractions(
                footballClient,
                txService
        );
    }


    @ParameterizedTest
    @NullSource
    @ValueSource(longs = {0L, -1L, -100L})
    @DisplayName("선수 API ID가 null 또는 0 이하이면 예외가 발생한다")
    void syncPlayer_invalidPlayerApiId(Long playerApiId) {

        // when & then
        assertThatThrownBy(() ->
                orchestrationService.syncPlayer(playerApiId))
                .isExactlyInstanceOf(
                        InvalidPlayerApiIdException.class
                );

        verifyNoInteractions(
                footballClient,
                txService
        );
    }


    @Test
    @DisplayName("외부 API 오류가 발생하면 예외를 전파하고 선수 저장을 수행하지 않는다")
    void syncPlayer_apiError() {

        // given
        Long playerApiId = 1485L;

        ApiFootballResponseException exception =
                new ApiFootballResponseException();

        given(footballClient.callExternalPlayerApi(playerApiId))
                .willThrow(exception);

        // when & then
        assertThatThrownBy(() ->
                orchestrationService.syncPlayer(playerApiId))
                .isSameAs(exception);

        verify(footballClient)
                .callExternalPlayerApi(playerApiId);

        verifyNoInteractions(txService);
    }


    @Test
    @DisplayName("외부 API 응답이 유효하지 않으면 선수 저장을 수행하지 않는다")
    void syncPlayer_invalidApiResponse() {

        // given
        Long playerApiId = 1485L;

        InvalidApiFootballResponseException exception =
                new InvalidApiFootballResponseException();

        given(footballClient.callExternalPlayerApi(playerApiId))
                .willThrow(exception);

        // when & then
        assertThatThrownBy(() ->
                orchestrationService.syncPlayer(playerApiId))
                .isSameAs(exception);

        verify(footballClient)
                .callExternalPlayerApi(playerApiId);

        verifyNoInteractions(txService);
    }


    @Test
    @DisplayName("TxService에서 선수 동기화 중 예외가 발생하면 그대로 전파한다")
    void syncPlayer_txServiceFailure() {

        // given
        Long playerApiId = 1485L;

        ApiFootballPlayerResponse.PlayerData playerData =
                new ApiFootballPlayerResponse.PlayerData(
                        playerApiId,
                        "Bruno Fernandes",
                        "Bruno Miguel",
                        "Fernandes"
                );

        PlayerSyncData playerSyncData = new PlayerSyncData(
                playerApiId,
                "Bruno Fernandes",
                "Bruno Miguel Fernandes"
        );

        RuntimeException exception =
                new RuntimeException("선수 저장 실패");

        given(footballClient.callExternalPlayerApi(playerApiId))
                .willReturn(playerData);

        given(txService.syncPlayer(playerSyncData))
                .willThrow(exception);

        // when & then
        assertThatThrownBy(() ->
                orchestrationService.syncPlayer(playerApiId))
                .isSameAs(exception);

        InOrder inOrder = inOrder(
                footballClient,
                txService
        );

        inOrder.verify(footballClient)
                .callExternalPlayerApi(playerApiId);

        inOrder.verify(txService)
                .syncPlayer(playerSyncData);

        verifyNoMoreInteractions(
                footballClient,
                txService
        );
    }
}