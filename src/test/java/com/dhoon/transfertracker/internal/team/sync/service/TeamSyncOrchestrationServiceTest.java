package com.dhoon.transfertracker.internal.team.sync.service;

import com.dhoon.transfertracker.external.football.client.ApiFootballHttpClient;
import com.dhoon.transfertracker.external.football.dto.response.ApiFootballTeamResponse;
import com.dhoon.transfertracker.external.football.exception.ApiFootballResponseException;
import com.dhoon.transfertracker.external.football.exception.InvalidApiFootballResponseException;
import com.dhoon.transfertracker.internal.team.domain.Team;
import com.dhoon.transfertracker.internal.team.exception.InvalidTeamApiIdException;
import com.dhoon.transfertracker.internal.team.sync.dto.record.TeamSyncData;
import com.dhoon.transfertracker.internal.team.sync.dto.response.TeamSaveResponseDto;
import com.dhoon.transfertracker.internal.team.sync.service.impl.TeamSyncOrchestrationService;
import com.dhoon.transfertracker.internal.team.sync.service.impl.TeamSyncTxService;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith(MockitoExtension.class)
public class TeamSyncOrchestrationServiceTest {

    @Mock
    private TeamSyncTxService txService;

    @Mock
    private ApiFootballHttpClient apiFootballHttpClient;

    @InjectMocks
    private TeamSyncOrchestrationService orchService;

    @Test
    @DisplayName("외부 API에서 팀 정보를 조회하고 내부 DTO로 변환하여 저장을 요청한다.")
    void syncTeam_success() {
        // given
        Long teamApiId = 123L;

        ApiFootballTeamResponse.TeamData teamData =
                new ApiFootballTeamResponse.TeamData(
                        teamApiId,
                        "testTeam",
                        "England",
                        false
                );

        TeamSyncData expectedSyncData = new TeamSyncData(teamApiId, "testTeam");

        TeamSaveResponseDto expectedResponse = TeamSaveResponseDto.of(Team.createTeam("testTeam", teamApiId));

        given(apiFootballHttpClient.callExternalTeamApi(teamApiId))
                .willReturn(teamData);

        given(txService.getOrCreateTeamResponse(expectedSyncData))
                .willReturn(expectedResponse);

        // when
        TeamSaveResponseDto response = orchService.syncTeam(teamApiId);

        // then
        assertThat(response).isSameAs(expectedResponse);

        verify(apiFootballHttpClient).callExternalTeamApi(teamApiId);
        verify(txService).getOrCreateTeamResponse(expectedSyncData);
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(longs = {0L, -1L})
    @DisplayName(value = "요청한 teamApiId 가 0 이하 & null 인경우, InvalidTeamApiId 예외가 발생한다.")
    void syncTeam_invalidTeamApiId(Long teamApiId) throws Exception {
        // when && then
        assertThatThrownBy(() -> orchService.syncTeam(teamApiId))
                .isInstanceOf(InvalidTeamApiIdException.class);

        verifyNoInteractions(txService);
        verifyNoInteractions(apiFootballHttpClient);
    }


    @Test
    @DisplayName("요청한 Team Api ID의 값과, 외부 API Response 의 Team Api Id 의 값이 다르면 InvalidApiFootballResponse 예외가 발생한다.")
    void syncTeam_diff_teamApiId() {
        // given
        Long requestTeamApiId = 123L;
        Long responseTeamApiId = 3L;

        ApiFootballTeamResponse.TeamData teamData =
                new ApiFootballTeamResponse.TeamData(
                        responseTeamApiId,
                        "testTeam",
                        "England",
                        false
                );

        given(apiFootballHttpClient.callExternalTeamApi(requestTeamApiId))
                .willReturn(teamData);

        // when && then
        assertThatThrownBy(() -> orchService.syncTeam(requestTeamApiId))
                .isInstanceOf(InvalidApiFootballResponseException.class);

        verify(apiFootballHttpClient).callExternalTeamApi(requestTeamApiId);
        verifyNoInteractions(txService);
    }

    @Test
    @DisplayName("외부 API에서 오류가 발생하면 DB 작업을 수행하지 않는다.")
    void syncTeam_error_httpClient() {
        // given
        given(apiFootballHttpClient.callExternalTeamApi(123L))
                .willThrow(new ApiFootballResponseException());

        // when && then
        assertThatThrownBy(() -> orchService.syncTeam(123L))
                .isInstanceOf(ApiFootballResponseException.class);

        verifyNoInteractions(txService);
        verify(apiFootballHttpClient).callExternalTeamApi(123L);
    }





}
