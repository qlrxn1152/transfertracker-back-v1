package com.dhoon.transfertracker.internal.team.sync.service;

import com.dhoon.transfertracker.external.football.client.ApiFootballHttpClient;
import com.dhoon.transfertracker.external.football.dto.response.ApiFootballTeamResponse;
import com.dhoon.transfertracker.external.football.exception.ApiFootballResponseException;
import com.dhoon.transfertracker.external.football.exception.InvalidApiFootballResponseException;
import com.dhoon.transfertracker.internal.team.domain.LeagueCode;
import com.dhoon.transfertracker.internal.team.domain.Team;
import com.dhoon.transfertracker.internal.team.exception.InvalidLeagueCodeValueException;
import com.dhoon.transfertracker.internal.team.exception.InvalidSeasonException;
import com.dhoon.transfertracker.internal.team.exception.InvalidTeamApiIdException;
import com.dhoon.transfertracker.internal.team.query.dto.response.record.TeamItemResponseDto;
import com.dhoon.transfertracker.internal.team.sync.dto.record.TeamSyncData;
import com.dhoon.transfertracker.internal.team.sync.dto.response.LeagueTeamsResponseDto;
import com.dhoon.transfertracker.internal.team.sync.dto.response.TeamSaveResponseDto;
import com.dhoon.transfertracker.internal.team.sync.service.impl.TeamSyncOrchestrationService;
import com.dhoon.transfertracker.internal.team.sync.service.impl.TeamSyncTxService;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.*;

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

    @Test
    @DisplayName("유효한 리그와 시즌이면 전체 팀 데이터를 변환하고 TxService를 한 번 호출한다.")
    void syncLeagueTeams_success() {
        // given
        LeagueCode leagueCode = LeagueCode.EPL;
        int season = leagueCode.resolveSeason(LocalDate.now());

        List<ApiFootballTeamResponse.TeamData> leagueTeams = List.of(
                new ApiFootballTeamResponse.TeamData(42L, "Arsenal", "England", false),
                new ApiFootballTeamResponse.TeamData(49L, "Chelsea", "England", false),
                new ApiFootballTeamResponse.TeamData(40L, "Liverpool", "England", false)
        );

        List<TeamSyncData> expectedSyncDatas = List.of(
                new TeamSyncData(42L, "Arsenal"),
                new TeamSyncData(49L, "Chelsea"),
                new TeamSyncData(40L, "Liverpool")
        );

        List<TeamItemResponseDto> expectedTeams = List.of(
                new TeamItemResponseDto(1L, "Arsenal", null),
                new TeamItemResponseDto(2L, "Chelsea", null),
                new TeamItemResponseDto(3L, "Liverpool", null)
        );

        given(apiFootballHttpClient.callExternalLeagueTeamsApi(leagueCode, season))
                .willReturn(leagueTeams);

        given(txService.getOrCreateTeamAndAssignLeagueResponse(expectedSyncDatas, leagueCode))
                .willReturn(expectedTeams);

        // when
        LeagueTeamsResponseDto response = orchService.syncLeagueTeams(leagueCode, season);

        // then
        assertThat(response)
                .usingRecursiveComparison()
                .isEqualTo(
                        LeagueTeamsResponseDto.of(leagueCode, expectedTeams)
                );

        verify(apiFootballHttpClient).callExternalLeagueTeamsApi(leagueCode, season);

        verify(txService).getOrCreateTeamAndAssignLeagueResponse(expectedSyncDatas, leagueCode);

        verifyNoMoreInteractions(apiFootballHttpClient, txService);
    }

    @Test
    @DisplayName("리그 코드가 null이면 예외가 발생한다.")
    void syncLeagueTeams_nullLeagueCode() {
        // given
        int season = LeagueCode.EPL.resolveSeason(LocalDate.now());

        // when && then
        assertThatThrownBy(() -> orchService.syncLeagueTeams(null, season))
                .isInstanceOf(InvalidLeagueCodeValueException.class);

        verifyNoInteractions(apiFootballHttpClient, txService);
    }

    @ParameterizedTest
    @EnumSource(
            value = LeagueCode.class,
            names = {
                    "CHAMPIONS_LEAGUE",
                    "EUROPA_LEAGUE",
                    "CONFERENCE_LEAGUE",
                    "FA_CUP",
                    "EFL_CUP",
                    "WORLD_CUP"
            }
    )
    @DisplayName("국내 리그가 아니면 리그 동기화를 할 수 없다.")
    void syncLeagueTeams_invalidLeagueCode(LeagueCode leagueCode) {
        // given
        int season = LeagueCode.EPL.resolveSeason(LocalDate.now());

        // when && then
        assertThatThrownBy(() -> orchService.syncLeagueTeams(leagueCode, season))
                .isInstanceOf(InvalidLeagueCodeValueException.class);

        verifyNoInteractions(apiFootballHttpClient, txService);
    }

    @Test
    @DisplayName("시즌이 null이면 예외가 발생한다.")
    void syncLeagueTeams_nullSeason() {
        // given
        LeagueCode leagueCode = LeagueCode.EPL;

        // when && then
        assertThatThrownBy(() -> orchService.syncLeagueTeams(leagueCode, null))
                .isInstanceOf(InvalidSeasonException.class);

        verifyNoInteractions(apiFootballHttpClient, txService);
    }

    @ParameterizedTest
    @ValueSource(ints = {-2, -1, 1, 2})
    @DisplayName("현재 시즌이 아니면 리그 동기화를 할 수 없다.")
    void syncLeagueTeams_invalidSeason(int offset) {
        // given
        LeagueCode leagueCode = LeagueCode.EPL;

        int currentSeason = leagueCode.resolveSeason(LocalDate.now());

        int invalidSeason = currentSeason + offset;

        // when && then
        assertThatThrownBy(() -> orchService.syncLeagueTeams(leagueCode, invalidSeason))
                .isInstanceOf(InvalidSeasonException.class);

        verifyNoInteractions(apiFootballHttpClient, txService);
    }

    @Test
    @DisplayName("외부 API 호출 중 예외가 발생하면 예외를 전파하고 DB 동기화를 수행하지 않는다.")
    void syncLeagueTeams_externalApiFailure() {
        // given
        LeagueCode leagueCode = LeagueCode.EPL;
        int season = leagueCode.resolveSeason(LocalDate.now());

        InvalidApiFootballResponseException exception = new InvalidApiFootballResponseException();
        given(apiFootballHttpClient.callExternalLeagueTeamsApi(leagueCode, season))
                .willThrow(exception);

        // when && then
        assertThatThrownBy(() -> orchService.syncLeagueTeams(leagueCode, season))
                .isSameAs(exception);

        verify(apiFootballHttpClient)
                .callExternalLeagueTeamsApi(leagueCode, season);

        verifyNoInteractions(txService);
    }

    @Test
    @DisplayName("DB 동기화 중 예외가 발생하면 기존 예외를 그대로 전파한다.")
    void syncLeagueTeams_txServiceFailure() {
        // given
        LeagueCode leagueCode = LeagueCode.EPL;
        int season = leagueCode.resolveSeason(LocalDate.now());

        List<ApiFootballTeamResponse.TeamData> leagueTeams = List.of(
                new ApiFootballTeamResponse.TeamData(42L, "Arsenal", "England", false),
                new ApiFootballTeamResponse.TeamData(49L, "Chelsea", "England", false)
        );

        List<TeamSyncData> expectedSyncDatas = List.of(
                new TeamSyncData(42L, "Arsenal"),
                new TeamSyncData(49L, "Chelsea")
        );

        DataIntegrityViolationException exception = new DataIntegrityViolationException("리그 팀 동기화 실패");

        given(apiFootballHttpClient.callExternalLeagueTeamsApi(leagueCode, season))
                .willReturn(leagueTeams);

        given(txService.getOrCreateTeamAndAssignLeagueResponse(expectedSyncDatas, leagueCode))
                .willThrow(exception);

        // when && then
        assertThatThrownBy(() -> orchService.syncLeagueTeams(leagueCode, season))
                .isSameAs(exception);

        verify(apiFootballHttpClient).callExternalLeagueTeamsApi(leagueCode, season);
        verify(txService).getOrCreateTeamAndAssignLeagueResponse(expectedSyncDatas, leagueCode);

        verifyNoMoreInteractions(apiFootballHttpClient, txService);
    }




}
