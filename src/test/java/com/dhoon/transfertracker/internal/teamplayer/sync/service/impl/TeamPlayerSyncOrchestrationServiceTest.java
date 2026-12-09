package com.dhoon.transfertracker.internal.teamplayer.sync.service.impl;

import com.dhoon.transfertracker.external.football.client.ApiFootballHttpClient;
import com.dhoon.transfertracker.external.football.dto.response.ApiFootballTeamPlayerResponse;
import com.dhoon.transfertracker.external.football.exception.ApiFootballResponseException;
import com.dhoon.transfertracker.external.football.exception.InvalidApiFootballResponseException;
import com.dhoon.transfertracker.internal.sync.player.dto.PlayerSyncData;
import com.dhoon.transfertracker.internal.sync.teamplayer.service.impl.TeamPlayerSyncOrchestrationService;
import com.dhoon.transfertracker.internal.sync.teamplayer.service.impl.TeamPlayerSyncTxService;
import com.dhoon.transfertracker.internal.team.exception.InvalidTeamApiIdException;
import com.dhoon.transfertracker.internal.sync.team.dto.record.TeamSyncData;
import com.dhoon.transfertracker.internal.teamplayer.exception.NationalTeamAssignmentException;
import com.dhoon.transfertracker.internal.sync.teamplayer.dto.record.TeamPlayersSaveResponse;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.client.RestClientException;

import java.util.List;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.BDDMockito.*;

@ExtendWith(MockitoExtension.class)
class TeamPlayerSyncOrchestrationServiceTest {

    @Mock
    private TeamPlayerSyncTxService txService;

    @Mock
    private ApiFootballHttpClient footballHttpClient;

    @InjectMocks
    private TeamPlayerSyncOrchestrationService orchestrationService;

    private static final Long TEAM_API_ID = 42L;


    @Test
    @DisplayName("외부 API에서 선수단을 조회하고 SyncData로 변환하여 저장한다")
    void syncTeamPlayers_success() {

        // given
        ApiFootballTeamPlayerResponse.ResponseItem squad =
                createSquadResponse();

        TeamSyncData teamSyncData =
                new TeamSyncData(42L, "Arsenal");

        List<PlayerSyncData> playerSyncDatas = List.of(
                new PlayerSyncData(100L, "Saka"),
                new PlayerSyncData(200L, "Rice"),
                new PlayerSyncData(300L, "White")
        );

        TeamPlayersSaveResponse expected = mock(TeamPlayersSaveResponse.class);

        given(footballHttpClient.callExternalTeamSquadApi(TEAM_API_ID))
                .willReturn(squad);

        given(txService.saveTeamPlayers(teamSyncData, playerSyncDatas))
                .willReturn(expected);

        // when
        TeamPlayersSaveResponse response = orchestrationService.syncTeamPlayers(TEAM_API_ID);

        // then
        assertThat(response).isSameAs(expected);

        InOrder inOrder = inOrder(footballHttpClient, txService);

        inOrder.verify(footballHttpClient)
                .callExternalTeamSquadApi(TEAM_API_ID);

        inOrder.verify(txService)
                .saveTeamPlayers(teamSyncData, playerSyncDatas);

        verifyNoMoreInteractions(footballHttpClient, txService);
    }


    @Test
    @DisplayName("선수가 한 명인 선수단도 정상적으로 동기화할 수 있다")
    void syncTeamPlayers_singlePlayer() {

        // given
        ApiFootballTeamPlayerResponse.ResponseItem squad =
                new ApiFootballTeamPlayerResponse.ResponseItem(
                        new ApiFootballTeamPlayerResponse.TeamData(
                                42L,
                                "Arsenal",
                                null
                        ),
                        List.of(
                                new ApiFootballTeamPlayerResponse.PlayerData(
                                        100L,
                                        "Saka",
                                        null,
                                        null,
                                        null,
                                        null
                                )
                        )
                );

        TeamSyncData teamSyncData =
                new TeamSyncData(42L, "Arsenal");

        List<PlayerSyncData> playerSyncDatas =
                List.of(new PlayerSyncData(100L, "Saka"));

        TeamPlayersSaveResponse expected =
                mock(TeamPlayersSaveResponse.class);

        given(footballHttpClient.callExternalTeamSquadApi(TEAM_API_ID))
                .willReturn(squad);

        given(txService.saveTeamPlayers(teamSyncData, playerSyncDatas))
                .willReturn(expected);

        // when
        TeamPlayersSaveResponse response =
                orchestrationService.syncTeamPlayers(TEAM_API_ID);

        // then
        assertThat(response).isSameAs(expected);

        verify(footballHttpClient)
                .callExternalTeamSquadApi(TEAM_API_ID);

        verify(txService)
                .saveTeamPlayers(teamSyncData, playerSyncDatas);
    }


    @ParameterizedTest
    @NullSource
    @ValueSource(longs = {0L, -1L, -100L})
    @DisplayName("팀 API ID가 유효하지 않으면 외부 API를 호출하지 않는다")
    void syncTeamPlayers_invalidTeamApiId(Long teamApiId) {

        // when & then
        assertThatThrownBy(() ->
                orchestrationService.syncTeamPlayers(teamApiId))
                .isInstanceOf(InvalidTeamApiIdException.class);

        verifyNoInteractions(footballHttpClient);
        verifyNoInteractions(txService);
    }


    @Test
    @DisplayName("외부 API 오류가 발생하면 DB 저장을 수행하지 않는다")
    void syncTeamPlayers_apiError() {

        // given
        ApiFootballResponseException exception =
                new ApiFootballResponseException();

        given(footballHttpClient.callExternalTeamSquadApi(TEAM_API_ID))
                .willThrow(exception);

        // when & then
        assertThatThrownBy(() ->
                orchestrationService.syncTeamPlayers(TEAM_API_ID))
                .isSameAs(exception);

        verify(footballHttpClient)
                .callExternalTeamSquadApi(TEAM_API_ID);

        verifyNoInteractions(txService);
    }


    @Test
    @DisplayName("외부 API 응답이 유효하지 않으면 DB 저장을 수행하지 않는다")
    void syncTeamPlayers_invalidApiResponse() {

        // given
        InvalidApiFootballResponseException exception =
                new InvalidApiFootballResponseException();

        given(footballHttpClient.callExternalTeamSquadApi(TEAM_API_ID))
                .willThrow(exception);

        // when & then
        assertThatThrownBy(() ->
                orchestrationService.syncTeamPlayers(TEAM_API_ID))
                .isSameAs(exception);

        verify(footballHttpClient)
                .callExternalTeamSquadApi(TEAM_API_ID);

        verifyNoInteractions(txService);
    }


    @Test
    @DisplayName("외부 API 통신에 실패하면 DB 저장을 수행하지 않는다")
    void syncTeamPlayers_externalApiFailure() {

        // given
        RestClientException exception =
                new RestClientException("API connection failed");

        given(footballHttpClient.callExternalTeamSquadApi(TEAM_API_ID))
                .willThrow(exception);

        // when & then
        assertThatThrownBy(() ->
                orchestrationService.syncTeamPlayers(TEAM_API_ID))
                .isSameAs(exception);

        verify(footballHttpClient)
                .callExternalTeamSquadApi(TEAM_API_ID);

        verifyNoInteractions(txService);
    }


    @Test
    @DisplayName("국가대표팀 소속 지정 예외를 그대로 전파한다")
    void syncTeamPlayers_nationalTeamAssignment() {

        // given
        ApiFootballTeamPlayerResponse.ResponseItem squad =
                createSquadResponse();

        TeamSyncData teamSyncData =
                new TeamSyncData(42L, "Arsenal");

        List<PlayerSyncData> playerSyncDatas = List.of(
                new PlayerSyncData(100L, "Saka"),
                new PlayerSyncData(200L, "Rice"),
                new PlayerSyncData(300L, "White")
        );

        NationalTeamAssignmentException exception =
                new NationalTeamAssignmentException();

        given(footballHttpClient.callExternalTeamSquadApi(TEAM_API_ID))
                .willReturn(squad);

        given(txService.saveTeamPlayers(teamSyncData, playerSyncDatas))
                .willThrow(exception);

        // when & then
        assertThatThrownBy(() ->
                orchestrationService.syncTeamPlayers(TEAM_API_ID))
                .isSameAs(exception);

        verify(footballHttpClient)
                .callExternalTeamSquadApi(TEAM_API_ID);

        verify(txService)
                .saveTeamPlayers(teamSyncData, playerSyncDatas);
    }


    // =========================================
    // Test Fixture
    // =========================================

    private ApiFootballTeamPlayerResponse.ResponseItem createSquadResponse() {

        ApiFootballTeamPlayerResponse.TeamData team =
                new ApiFootballTeamPlayerResponse.TeamData(
                        42L,
                        "Arsenal",
                        "team-logo"
                );

        List<ApiFootballTeamPlayerResponse.PlayerData> players =
                List.of(
                        new ApiFootballTeamPlayerResponse.PlayerData(
                                100L,
                                "Saka",
                                25,
                                7,
                                "Attacker",
                                "saka-photo"
                        ),
                        new ApiFootballTeamPlayerResponse.PlayerData(
                                200L,
                                "Rice",
                                27,
                                41,
                                "Midfielder",
                                "rice-photo"
                        ),
                        new ApiFootballTeamPlayerResponse.PlayerData(
                                300L,
                                "White",
                                29,
                                4,
                                "Defender",
                                "white-photo"
                        )
                );

        return new ApiFootballTeamPlayerResponse.ResponseItem(
                team,
                players
        );
    }
}