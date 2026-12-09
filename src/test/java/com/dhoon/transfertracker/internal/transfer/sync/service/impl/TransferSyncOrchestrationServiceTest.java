package com.dhoon.transfertracker.internal.transfer.sync.service.impl;

import com.dhoon.transfertracker.external.football.client.ApiFootballHttpClient;
import com.dhoon.transfertracker.external.football.dto.response.ApiFootballPlayerTransfersResponse;
import com.dhoon.transfertracker.external.football.exception.ApiFootballResponseException;
import com.dhoon.transfertracker.external.football.exception.InvalidApiFootballResponseException;
import com.dhoon.transfertracker.internal.player.exception.InvalidPlayerApiIdException;
import com.dhoon.transfertracker.internal.sync.transfer.dto.record.PlayerTransferItem;
import com.dhoon.transfertracker.internal.sync.transfer.dto.record.PlayerTransferSyncData;
import com.dhoon.transfertracker.internal.sync.transfer.dto.record.PlayerTransferTeamSyncData;
import com.dhoon.transfertracker.internal.sync.transfer.dto.record.PlayerTransfers;
import com.dhoon.transfertracker.internal.sync.transfer.dto.record.TransferPlayerSyncData;
import com.dhoon.transfertracker.internal.sync.transfer.service.impl.TransferSyncOrchestrationService;
import com.dhoon.transfertracker.internal.sync.transfer.service.impl.TransferSyncTxService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.web.client.ResourceAccessException;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.BDDMockito.*;

@ExtendWith(MockitoExtension.class)
class TransferSyncOrchestrationServiceTest {

    private static final Long PLAYER_API_ID = 100L;

    private static final Long PLAYER_ID = 1L;

    private static final Long IN_TEAM_API_ID = 49L;

    private static final Long OUT_TEAM_API_ID = 42L;

    private static final String PLAYER_NAME = "Saka";

    private static final LocalDate TRANSFER_DATE =
            LocalDate.of(2026, 7, 1);

    private static final String TRANSFER_TYPE = "Loan";

    @Mock
    private ApiFootballHttpClient apiFootballHttpClient;

    @Mock
    private TransferSyncTxService txService;

    @InjectMocks
    private TransferSyncOrchestrationService orchestrationService;


    // ================================================
    // 정상 동기화
    // ================================================

    @Test
    @DisplayName("외부 API의 선수 이적 정보를 변환하여 TxService에 전달한다")
    void syncPlayerTransfers_success() {

        // given
        ApiFootballPlayerTransfersResponse.ResponseItem apiResponse =
                createDefaultApiResponse();

        PlayerTransfers expectedResponse =
                createDefaultPlayerTransfers();

        given(apiFootballHttpClient
                .callExternalPlayerTransferApi(PLAYER_API_ID))
                .willReturn(apiResponse);

        given(txService.syncPlayerTransfers(
                any(TransferPlayerSyncData.class)
        )).willReturn(expectedResponse);

        // when
        PlayerTransfers response =
                orchestrationService.syncPlayerTransfers(
                        PLAYER_API_ID
                );

        // then
        ArgumentCaptor<TransferPlayerSyncData> captor =
                ArgumentCaptor.forClass(TransferPlayerSyncData.class);

        verify(apiFootballHttpClient)
                .callExternalPlayerTransferApi(PLAYER_API_ID);

        verify(txService)
                .syncPlayerTransfers(captor.capture());

        TransferPlayerSyncData capturedData =
                captor.getValue();

        assertThat(capturedData.playerId())
                .isEqualTo(PLAYER_API_ID);

        assertThat(capturedData.playerName())
                .isEqualTo(PLAYER_NAME);

        assertThat(capturedData.transfers())
                .hasSize(1);

        assertThat(response)
                .isSameAs(expectedResponse);

        verifyNoMoreInteractions(
                apiFootballHttpClient,
                txService
        );
    }


    @Test
    @DisplayName("외부 API 호출 이후 TxService를 호출한다")
    void syncPlayerTransfers_callOrder() {

        // given
        given(apiFootballHttpClient
                .callExternalPlayerTransferApi(PLAYER_API_ID))
                .willReturn(createDefaultApiResponse());

        given(txService.syncPlayerTransfers(
                any(TransferPlayerSyncData.class)
        )).willReturn(createDefaultPlayerTransfers());

        // when
        orchestrationService.syncPlayerTransfers(
                PLAYER_API_ID
        );

        // then
        InOrder inOrder = inOrder(
                apiFootballHttpClient,
                txService
        );

        inOrder.verify(apiFootballHttpClient)
                .callExternalPlayerTransferApi(PLAYER_API_ID);

        inOrder.verify(txService)
                .syncPlayerTransfers(
                        any(TransferPlayerSyncData.class)
                );

        inOrder.verifyNoMoreInteractions();
    }


    // ================================================
    // SyncData 변환
    // ================================================

    @Test
    @DisplayName("외부 API의 선수 ID와 이름을 내부 SyncData로 변환한다")
    void syncPlayerTransfers_convertPlayerData() {

        // given
        given(apiFootballHttpClient
                .callExternalPlayerTransferApi(PLAYER_API_ID))
                .willReturn(createDefaultApiResponse());

        given(txService.syncPlayerTransfers(
                any(TransferPlayerSyncData.class)
        )).willReturn(createDefaultPlayerTransfers());

        // when
        orchestrationService.syncPlayerTransfers(
                PLAYER_API_ID
        );

        // then
        TransferPlayerSyncData syncData =
                captureSyncData();

        assertThat(syncData.playerId())
                .isEqualTo(PLAYER_API_ID);

        assertThat(syncData.playerName())
                .isEqualTo(PLAYER_NAME);
    }


    @Test
    @DisplayName("이적 날짜를 String에서 LocalDate로 변환한다")
    void syncPlayerTransfers_convertTransferDate() {

        // given
        given(apiFootballHttpClient
                .callExternalPlayerTransferApi(PLAYER_API_ID))
                .willReturn(createDefaultApiResponse());

        given(txService.syncPlayerTransfers(
                any(TransferPlayerSyncData.class)
        )).willReturn(createDefaultPlayerTransfers());

        // when
        orchestrationService.syncPlayerTransfers(
                PLAYER_API_ID
        );

        // then
        TransferPlayerSyncData syncData =
                captureSyncData();

        PlayerTransferSyncData transferData =
                syncData.transfers().getFirst();

        assertThat(transferData.date())
                .isEqualTo(TRANSFER_DATE);
    }


    @Test
    @DisplayName("외부 API의 이적 유형을 그대로 전달한다")
    void syncPlayerTransfers_convertTransferType() {

        // given
        given(apiFootballHttpClient
                .callExternalPlayerTransferApi(PLAYER_API_ID))
                .willReturn(createDefaultApiResponse());

        given(txService.syncPlayerTransfers(
                any(TransferPlayerSyncData.class)
        )).willReturn(createDefaultPlayerTransfers());

        // when
        orchestrationService.syncPlayerTransfers(
                PLAYER_API_ID
        );

        // then
        TransferPlayerSyncData syncData =
                captureSyncData();

        assertThat(syncData.transfers().getFirst().type())
                .isEqualTo(TRANSFER_TYPE);
    }


    @Test
    @DisplayName("영입 팀과 방출 팀 정보를 올바르게 변환한다")
    void syncPlayerTransfers_convertTeamData() {

        // given
        given(apiFootballHttpClient
                .callExternalPlayerTransferApi(PLAYER_API_ID))
                .willReturn(createDefaultApiResponse());

        given(txService.syncPlayerTransfers(
                any(TransferPlayerSyncData.class)
        )).willReturn(createDefaultPlayerTransfers());

        // when
        orchestrationService.syncPlayerTransfers(
                PLAYER_API_ID
        );

        // then
        TransferPlayerSyncData syncData =
                captureSyncData();

        PlayerTransferSyncData transferData =
                syncData.transfers().getFirst();

        PlayerTransferTeamSyncData inTeam =
                transferData.inTeam();

        PlayerTransferTeamSyncData outTeam =
                transferData.outTeam();

        assertThat(inTeam.teamId())
                .isEqualTo(IN_TEAM_API_ID);

        assertThat(inTeam.teamName())
                .isEqualTo("Chelsea");

        assertThat(outTeam.teamId())
                .isEqualTo(OUT_TEAM_API_ID);

        assertThat(outTeam.teamName())
                .isEqualTo("Arsenal");
    }


    @Test
    @DisplayName("외부 응답의 logo 대신 API ID 기반 팀 로고 URL을 생성한다")
    void syncPlayerTransfers_convertTeamLogoUrl() {

        // given
        given(apiFootballHttpClient
                .callExternalPlayerTransferApi(PLAYER_API_ID))
                .willReturn(createDefaultApiResponse());

        given(txService.syncPlayerTransfers(
                any(TransferPlayerSyncData.class)
        )).willReturn(createDefaultPlayerTransfers());

        // when
        orchestrationService.syncPlayerTransfers(
                PLAYER_API_ID
        );

        // then
        PlayerTransferSyncData transferData =
                captureSyncData().transfers().getFirst();

        assertThat(transferData.inTeam().teamLogoUrl())
                .isEqualTo(
                        "https://media.api-sports.io/football/teams/49.png"
                );

        assertThat(transferData.outTeam().teamLogoUrl())
                .isEqualTo(
                        "https://media.api-sports.io/football/teams/42.png"
                );
    }


    @ParameterizedTest
    @ValueSource(strings = {
            "Free",
            "Loan",
            "N/A",
            "€ 50M"
    })
    @DisplayName("다양한 이적 유형 및 이적료 문자열을 그대로 전달한다")
    void syncPlayerTransfers_variousTransferTypes(
            String transferType
    ) {

        // given
        var transfer = createApiTransfer(
                "2026-07-01",
                transferType,
                IN_TEAM_API_ID,
                "Chelsea",
                OUT_TEAM_API_ID,
                "Arsenal"
        );

        var apiResponse = createApiResponse(
                List.of(transfer)
        );

        given(apiFootballHttpClient
                .callExternalPlayerTransferApi(PLAYER_API_ID))
                .willReturn(apiResponse);

        given(txService.syncPlayerTransfers(
                any(TransferPlayerSyncData.class)
        )).willReturn(createDefaultPlayerTransfers());

        // when
        orchestrationService.syncPlayerTransfers(
                PLAYER_API_ID
        );

        // then
        TransferPlayerSyncData syncData =
                captureSyncData();

        assertThat(syncData.transfers().getFirst().type())
                .isEqualTo(transferType);
    }


    // ================================================
    // 복수 이적 기록
    // ================================================

    @Test
    @DisplayName("여러 이적 기록을 모두 내부 SyncData로 변환한다")
    void syncPlayerTransfers_multipleTransfers() {

        // given
        var firstTransfer = createApiTransfer(
                "2026-07-01",
                "Loan",
                49L,
                "Chelsea",
                42L,
                "Arsenal"
        );

        var secondTransfer = createApiTransfer(
                "2024-07-01",
                "Free",
                42L,
                "Arsenal",
                40L,
                "Liverpool"
        );

        var thirdTransfer = createApiTransfer(
                "2022-07-01",
                "€ 50M",
                40L,
                "Liverpool",
                33L,
                "Manchester United"
        );

        var apiResponse = createApiResponse(
                List.of(
                        firstTransfer,
                        secondTransfer,
                        thirdTransfer
                )
        );

        given(apiFootballHttpClient
                .callExternalPlayerTransferApi(PLAYER_API_ID))
                .willReturn(apiResponse);

        given(txService.syncPlayerTransfers(
                any(TransferPlayerSyncData.class)
        )).willReturn(createDefaultPlayerTransfers());

        // when
        orchestrationService.syncPlayerTransfers(
                PLAYER_API_ID
        );

        // then
        TransferPlayerSyncData syncData =
                captureSyncData();

        assertThat(syncData.transfers())
                .hasSize(3);

        assertThat(syncData.transfers())
                .extracting(PlayerTransferSyncData::date)
                .containsExactly(
                        LocalDate.of(2026, 7, 1),
                        LocalDate.of(2024, 7, 1),
                        LocalDate.of(2022, 7, 1)
                );

        assertThat(syncData.transfers())
                .extracting(PlayerTransferSyncData::type)
                .containsExactly(
                        "Loan",
                        "Free",
                        "€ 50M"
                );

        assertThat(syncData.transfers())
                .extracting(t -> t.inTeam().teamId())
                .containsExactly(
                        49L,
                        42L,
                        40L
                );

        assertThat(syncData.transfers())
                .extracting(t -> t.outTeam().teamId())
                .containsExactly(
                        42L,
                        40L,
                        33L
                );

        verify(txService, times(1))
                .syncPlayerTransfers(
                        any(TransferPlayerSyncData.class)
                );
    }


    @Test
    @DisplayName("외부 API의 이적 기록 순서를 임의로 변경하지 않는다")
    void syncPlayerTransfers_preserveTransferOrder() {

        // given
        var firstTransfer = createApiTransfer(
                "2022-07-01",
                "Free",
                49L,
                "Chelsea",
                42L,
                "Arsenal"
        );

        var secondTransfer = createApiTransfer(
                "2026-07-01",
                "Loan",
                42L,
                "Arsenal",
                40L,
                "Liverpool"
        );

        given(apiFootballHttpClient
                .callExternalPlayerTransferApi(PLAYER_API_ID))
                .willReturn(createApiResponse(
                        List.of(firstTransfer, secondTransfer)
                ));

        given(txService.syncPlayerTransfers(
                any(TransferPlayerSyncData.class)
        )).willReturn(createDefaultPlayerTransfers());

        // when
        orchestrationService.syncPlayerTransfers(
                PLAYER_API_ID
        );

        // then
        TransferPlayerSyncData syncData =
                captureSyncData();

        assertThat(syncData.transfers())
                .extracting(PlayerTransferSyncData::date)
                .containsExactly(
                        LocalDate.of(2022, 7, 1),
                        LocalDate.of(2026, 7, 1)
                );
    }


    // ================================================
    // 빈 이적 목록
    // ================================================

    @Test
    @DisplayName("이적 기록이 없어도 선수 정보와 빈 리스트를 TxService에 전달한다")
    void syncPlayerTransfers_emptyTransfers() {

        // given
        var apiResponse =
                createApiResponse(List.of());

        PlayerTransfers expectedResponse =
                new PlayerTransfers(
                        PLAYER_ID,
                        PLAYER_NAME,
                        "https://media.api-sports.io/football/players/100.png",
                        List.of()
                );

        given(apiFootballHttpClient
                .callExternalPlayerTransferApi(PLAYER_API_ID))
                .willReturn(apiResponse);

        given(txService.syncPlayerTransfers(
                any(TransferPlayerSyncData.class)
        )).willReturn(expectedResponse);

        // when
        PlayerTransfers response =
                orchestrationService.syncPlayerTransfers(
                        PLAYER_API_ID
                );

        // then
        TransferPlayerSyncData syncData =
                captureSyncData();

        assertThat(syncData.playerId())
                .isEqualTo(PLAYER_API_ID);

        assertThat(syncData.playerName())
                .isEqualTo(PLAYER_NAME);

        assertThat(syncData.transfers())
                .isNotNull()
                .isEmpty();

        assertThat(response)
                .isSameAs(expectedResponse);

        assertThat(response.playerTransfers())
                .isEmpty();
    }


    // ================================================
    // 요청 파라미터 검증
    // ================================================

    @ParameterizedTest
    @NullSource
    @ValueSource(longs = {
            0L,
            -1L,
            -100L,
            Long.MIN_VALUE
    })
    @DisplayName("선수 API ID가 null 또는 0 이하이면 예외가 발생한다")
    void syncPlayerTransfers_invalidPlayerApiId(
            Long playerApiId
    ) {

        // when & then
        assertThatThrownBy(() ->
                orchestrationService.syncPlayerTransfers(
                        playerApiId
                )
        ).isInstanceOf(
                InvalidPlayerApiIdException.class
        );

        verifyNoInteractions(
                apiFootballHttpClient,
                txService
        );
    }


    @ParameterizedTest
    @ValueSource(longs = {
            1L,
            100L,
            Long.MAX_VALUE
    })
    @DisplayName("양수인 선수 API ID는 외부 API에 전달한다")
    void syncPlayerTransfers_validPlayerApiId(
            Long playerApiId
    ) {

        // given
        var apiResponse =
                new ApiFootballPlayerTransfersResponse.ResponseItem(
                        new ApiFootballPlayerTransfersResponse.PlayerData(
                                playerApiId,
                                PLAYER_NAME
                        ),
                        List.of()
                );

        given(apiFootballHttpClient
                .callExternalPlayerTransferApi(playerApiId))
                .willReturn(apiResponse);

        given(txService.syncPlayerTransfers(
                any(TransferPlayerSyncData.class)
        )).willReturn(createDefaultPlayerTransfers());

        // when
        orchestrationService.syncPlayerTransfers(
                playerApiId
        );

        // then
        verify(apiFootballHttpClient)
                .callExternalPlayerTransferApi(playerApiId);

        TransferPlayerSyncData syncData =
                captureSyncData();

        assertThat(syncData.playerId())
                .isEqualTo(playerApiId);
    }


    // ================================================
    // 외부 API 예외 처리
    // ================================================

    @Test
    @DisplayName("외부 API 오류가 발생하면 TxService를 호출하지 않는다")
    void syncPlayerTransfers_apiFailure() {

        // given
        ApiFootballResponseException exception =
                new ApiFootballResponseException();

        given(apiFootballHttpClient
                .callExternalPlayerTransferApi(PLAYER_API_ID))
                .willThrow(exception);

        // when & then
        assertThatThrownBy(() ->
                orchestrationService.syncPlayerTransfers(
                        PLAYER_API_ID
                )
        ).isSameAs(exception);

        verify(apiFootballHttpClient)
                .callExternalPlayerTransferApi(PLAYER_API_ID);

        verifyNoInteractions(txService);
    }


    @Test
    @DisplayName("외부 API 응답 검증 실패 시 TxService를 호출하지 않는다")
    void syncPlayerTransfers_invalidApiResponse() {

        // given
        InvalidApiFootballResponseException exception =
                new InvalidApiFootballResponseException();

        given(apiFootballHttpClient
                .callExternalPlayerTransferApi(PLAYER_API_ID))
                .willThrow(exception);

        // when & then
        assertThatThrownBy(() ->
                orchestrationService.syncPlayerTransfers(
                        PLAYER_API_ID
                )
        ).isSameAs(exception);

        verifyNoInteractions(txService);
    }


    @Test
    @DisplayName("외부 API 네트워크 오류가 발생하면 예외를 그대로 전달한다")
    void syncPlayerTransfers_networkFailure() {

        // given
        ResourceAccessException exception =
                new ResourceAccessException(
                        "External API connection failed"
                );

        given(apiFootballHttpClient
                .callExternalPlayerTransferApi(PLAYER_API_ID))
                .willThrow(exception);

        // when & then
        assertThatThrownBy(() ->
                orchestrationService.syncPlayerTransfers(
                        PLAYER_API_ID
                )
        ).isSameAs(exception);

        verifyNoInteractions(txService);
    }


    // ================================================
    // 데이터 변환 실패
    // ================================================

    @Test
    @DisplayName("SyncData 변환 과정에서 날짜 파싱이 실패하면 TxService를 호출하지 않는다")
    void syncPlayerTransfers_conversionFailure() {

        // given
        var invalidTransfer = createApiTransfer(
                "invalid-date",
                "Loan",
                IN_TEAM_API_ID,
                "Chelsea",
                OUT_TEAM_API_ID,
                "Arsenal"
        );

        given(apiFootballHttpClient
                .callExternalPlayerTransferApi(PLAYER_API_ID))
                .willReturn(createApiResponse(
                        List.of(invalidTransfer)
                ));

        // when & then
        assertThatThrownBy(() ->
                orchestrationService.syncPlayerTransfers(
                        PLAYER_API_ID
                )
        ).isInstanceOf(
                DateTimeParseException.class
        );

        verifyNoInteractions(txService);
    }


    @Test
    @DisplayName("여러 이적 기록 중 하나의 변환에 실패해도 TxService를 호출하지 않는다")
    void syncPlayerTransfers_secondTransferConversionFailure() {

        // given
        var validTransfer = createApiTransfer(
                "2026-07-01",
                "Loan",
                IN_TEAM_API_ID,
                "Chelsea",
                OUT_TEAM_API_ID,
                "Arsenal"
        );

        var invalidTransfer = createApiTransfer(
                "invalid-date",
                "Free",
                OUT_TEAM_API_ID,
                "Arsenal",
                40L,
                "Liverpool"
        );

        given(apiFootballHttpClient
                .callExternalPlayerTransferApi(PLAYER_API_ID))
                .willReturn(createApiResponse(
                        List.of(
                                validTransfer,
                                invalidTransfer
                        )
                ));

        // when & then
        assertThatThrownBy(() ->
                orchestrationService.syncPlayerTransfers(
                        PLAYER_API_ID
                )
        ).isInstanceOf(
                DateTimeParseException.class
        );

        verifyNoInteractions(txService);
    }


    // ================================================
    // TxService 예외 처리
    // ================================================

    @Test
    @DisplayName("TxService에서 저장 예외가 발생하면 그대로 전달한다")
    void syncPlayerTransfers_txServiceFailure() {

        // given
        DataIntegrityViolationException exception =
                new DataIntegrityViolationException(
                        "Transfer insert failed"
                );

        given(apiFootballHttpClient
                .callExternalPlayerTransferApi(PLAYER_API_ID))
                .willReturn(createDefaultApiResponse());

        given(txService.syncPlayerTransfers(
                any(TransferPlayerSyncData.class)
        )).willThrow(exception);

        // when & then
        assertThatThrownBy(() ->
                orchestrationService.syncPlayerTransfers(
                        PLAYER_API_ID
                )
        ).isSameAs(exception);

        verify(apiFootballHttpClient, times(1))
                .callExternalPlayerTransferApi(PLAYER_API_ID);

        verify(txService, times(1))
                .syncPlayerTransfers(
                        any(TransferPlayerSyncData.class)
                );
    }


    // ================================================
    // 응답 객체 반환
    // ================================================

    @Test
    @DisplayName("TxService에서 반환한 응답 객체를 변경하지 않고 반환한다")
    void syncPlayerTransfers_returnTxServiceResponse() {

        // given
        PlayerTransfers expectedResponse =
                new PlayerTransfers(
                        PLAYER_ID,
                        "부카요 사카",
                        "https://media.api-sports.io/football/players/100.png",
                        List.of(
                                new PlayerTransferItem(
                                        10L,
                                        "첼시",
                                        "https://media.api-sports.io/football/teams/49.png",
                                        20L,
                                        "아스널",
                                        "https://media.api-sports.io/football/teams/42.png",
                                        "Free",
                                        TRANSFER_DATE
                                )
                        )
                );

        given(apiFootballHttpClient
                .callExternalPlayerTransferApi(PLAYER_API_ID))
                .willReturn(createDefaultApiResponse());

        given(txService.syncPlayerTransfers(
                any(TransferPlayerSyncData.class)
        )).willReturn(expectedResponse);

        // when
        PlayerTransfers response =
                orchestrationService.syncPlayerTransfers(
                        PLAYER_API_ID
                );

        // then
        assertThat(response)
                .isSameAs(expectedResponse);

        assertThat(response.playerName())
                .isEqualTo("부카요 사카");

        assertThat(response.playerTransfers()
                .getFirst()
                .transferType())
                .isEqualTo("Free");
    }


    // ================================================
    // ArgumentCaptor
    // ================================================

    private TransferPlayerSyncData captureSyncData() {

        ArgumentCaptor<TransferPlayerSyncData> captor =
                ArgumentCaptor.forClass(
                        TransferPlayerSyncData.class
                );

        verify(txService)
                .syncPlayerTransfers(captor.capture());

        return captor.getValue();
    }


    // ================================================
    // External API Response Fixture
    // ================================================

    private ApiFootballPlayerTransfersResponse.ResponseItem
    createDefaultApiResponse() {

        return createApiResponse(
                List.of(
                        createApiTransfer(
                                "2026-07-01",
                                TRANSFER_TYPE,
                                IN_TEAM_API_ID,
                                "Chelsea",
                                OUT_TEAM_API_ID,
                                "Arsenal"
                        )
                )
        );
    }


    private ApiFootballPlayerTransfersResponse.ResponseItem
    createApiResponse(
            List<ApiFootballPlayerTransfersResponse.TransferData>
                    transfers
    ) {

        var playerData =
                new ApiFootballPlayerTransfersResponse.PlayerData(
                        PLAYER_API_ID,
                        PLAYER_NAME
                );

        return new ApiFootballPlayerTransfersResponse.ResponseItem(
                playerData,
                transfers
        );
    }


    private ApiFootballPlayerTransfersResponse.TransferData
    createApiTransfer(
            String date,
            String type,
            Long inTeamId,
            String inTeamName,
            Long outTeamId,
            String outTeamName
    ) {

        var inTeam =
                new ApiFootballPlayerTransfersResponse.TeamData(
                        inTeamId,
                        inTeamName,
                        "external-in-team-logo"
                );

        var outTeam =
                new ApiFootballPlayerTransfersResponse.TeamData(
                        outTeamId,
                        outTeamName,
                        "external-out-team-logo"
                );

        var teams =
                new ApiFootballPlayerTransfersResponse.TransferTeams(
                        inTeam,
                        outTeam
                );

        return new ApiFootballPlayerTransfersResponse.TransferData(
                date,
                type,
                teams
        );
    }


    // ================================================
    // Response Fixture
    // ================================================

    private PlayerTransfers createDefaultPlayerTransfers() {

        PlayerTransferItem transferItem =
                new PlayerTransferItem(
                        10L,
                        "Chelsea",
                        "https://media.api-sports.io/football/teams/49.png",
                        20L,
                        "Arsenal",
                        "https://media.api-sports.io/football/teams/42.png",
                        TRANSFER_TYPE,
                        TRANSFER_DATE
                );

        return new PlayerTransfers(
                PLAYER_ID,
                PLAYER_NAME,
                "https://media.api-sports.io/football/players/100.png",
                List.of(transferItem)
        );
    }
}