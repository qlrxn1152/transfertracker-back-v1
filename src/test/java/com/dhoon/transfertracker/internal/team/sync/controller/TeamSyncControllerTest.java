package com.dhoon.transfertracker.internal.team.sync.controller;

import com.dhoon.transfertracker.external.football.exception.ApiFootballResponseException;
import com.dhoon.transfertracker.external.football.exception.InvalidApiFootballResponseException;
import com.dhoon.transfertracker.internal.member.repository.MemberRepository;
import com.dhoon.transfertracker.internal.sync.team.controller.TeamSyncController;
import com.dhoon.transfertracker.internal.team.domain.LeagueCode;
import com.dhoon.transfertracker.internal.team.domain.Team;
import com.dhoon.transfertracker.internal.team.exception.InvalidLeagueCodeValueException;
import com.dhoon.transfertracker.internal.team.exception.InvalidSeasonException;
import com.dhoon.transfertracker.internal.team.exception.InvalidTeamApiIdException;
import com.dhoon.transfertracker.internal.team.query.dto.response.TeamItemResponse;
import com.dhoon.transfertracker.internal.sync.team.dto.response.LeagueTeamsResponseDto;
import com.dhoon.transfertracker.internal.sync.team.dto.response.TeamSaveResponseDto;
import com.dhoon.transfertracker.internal.sync.team.service.impl.TeamSyncOrchestrationService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(TeamSyncController.class)
@AutoConfigureMockMvc(addFilters = false)
class TeamSyncControllerTest {

    private static final String TEAM_SYNC_URL = "/api/admin/sync/teams/{teamApiId}";
    private static final String LEAGUE_SYNC_URL = "/api/admin/sync/teams/league/{leagueCode}/season/{season}";
    private static final int SEASON = 2026;

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private TeamSyncOrchestrationService orchService;

    @MockitoBean
    private MemberRepository memberRepository;

    // 단일 팀 동기화

    @Test
    @DisplayName("단일 팀 동기화에 성공하면 200 응답을 반환한다.")
    void syncTeam_success() throws Exception {
        given(orchService.syncTeam(123L))
                .willReturn(TeamSaveResponseDto.of(Team.createTeam("testTeam", 123L)));

        mockMvc.perform(post(TEAM_SYNC_URL, 123L))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.teamName").value("testTeam"))
                .andExpect(jsonPath("$.teamAPIId").value(123));

        verify(orchService).syncTeam(123L);
    }

    @ParameterizedTest
    @ValueSource(longs = {0L, -1L})
    @DisplayName("유효하지 않은 팀 API ID는 400 응답을 반환한다.")
    void syncTeam_invalidTeamApiId(long id) throws Exception {
        given(orchService.syncTeam(id)).willThrow(new InvalidTeamApiIdException());

        mockMvc.perform(post(TEAM_SYNC_URL, id))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_TEAM_API_ID"))
                .andExpect(jsonPath("$.message").value("유효하지 않은 외부 팀 아이디입니다."));

        verify(orchService).syncTeam(id);
    }

    @ParameterizedTest
    @ValueSource(strings = {"abc", "null"})
    @DisplayName("팀 API ID 타입 변환에 실패하면 400 응답을 반환한다.")
    void syncTeam_invalidType(String id) throws Exception {
        mockMvc.perform(post(TEAM_SYNC_URL, id))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_PARAMETER_TYPE"));
        verifyNoInteractions(orchService);
    }

    @Test
    @DisplayName("단일 팀 외부 API 오류는 502 응답을 반환한다.")
    void syncTeam_externalApiError() throws Exception {
        given(orchService.syncTeam(123L)).willThrow(new ApiFootballResponseException());
        mockMvc.perform(post(TEAM_SYNC_URL, 123L))
                .andExpect(status().isBadGateway())
                .andExpect(jsonPath("$.code").value("API_FOOTBALL_RESPONSE_ERROR"))
                .andExpect(jsonPath("$.message").value("외부 축구 API에서 오류가 발생했습니다."));
        verify(orchService).syncTeam(123L);
    }

    @Test
    @DisplayName("단일 팀 외부 API 응답 검증 실패는 502 응답을 반환한다.")
    void syncTeam_invalidExternalResponse() throws Exception {
        given(orchService.syncTeam(123L)).willThrow(new InvalidApiFootballResponseException());
        mockMvc.perform(post(TEAM_SYNC_URL, 123L))
                .andExpect(status().isBadGateway())
                .andExpect(jsonPath("$.code").value("INVALID_API_FOOTBALL_RESPONSE"))
                .andExpect(jsonPath("$.message").value("외부 축구 API의 응답 데이터가 올바르지 않습니다."));
        verify(orchService).syncTeam(123L);
    }

    // 리그 팀 동기화

    @Test
    @DisplayName("리그 동기화에 성공하면 201 응답과 팀 목록을 반환한다.")
    void syncLeagueTeams_success() throws Exception {
        List<TeamItemResponse> teams = List.of(
                new TeamItemResponse(1L, "Arsenal", "logo-1",null),
                new TeamItemResponse(2L, "Chelsea", "logo-2",null),
                new TeamItemResponse(3L, "Liverpool", "logo-3",null));
        given(orchService.syncLeagueTeams(LeagueCode.EPL, SEASON))
                .willReturn(LeagueTeamsResponseDto.of(LeagueCode.EPL, teams));

        mockMvc.perform(post(LEAGUE_SYNC_URL, "EPL", SEASON))
                .andExpect(status().isCreated())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.leagueCode").value("EPL"))
                .andExpect(jsonPath("$.teams.length()").value(3))
                .andExpect(jsonPath("$.teams[0].teamId").value(1))
                .andExpect(jsonPath("$.teams[0].teamName").value("Arsenal"))
                .andExpect(jsonPath("$.teams[1].teamId").value(2))
                .andExpect(jsonPath("$.teams[1].teamName").value("Chelsea"))
                .andExpect(jsonPath("$.teams[2].teamId").value(3))
                .andExpect(jsonPath("$.teams[2].teamName").value("Liverpool"));
        verify(orchService).syncLeagueTeams(LeagueCode.EPL, SEASON);
    }

    @ParameterizedTest
    @ValueSource(strings = {"INVALID_LEAGUE", "123", "null"})
    @DisplayName("존재하지 않는 LeagueCode는 400 응답을 반환한다.")
    void syncLeagueTeams_invalidLeagueCodeType(String leagueCode) throws Exception {
        mockMvc.perform(post(LEAGUE_SYNC_URL, leagueCode, SEASON))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_PARAMETER_TYPE"));
        verifyNoInteractions(orchService);
    }

    @ParameterizedTest
    @EnumSource(value = LeagueCode.class, names = {
            "CHAMPIONS_LEAGUE", "EUROPA_LEAGUE", "CONFERENCE_LEAGUE",
            "FA_CUP", "EFL_CUP", "WORLD_CUP"
    })
    @DisplayName("지원하지 않는 리그는 400 응답을 반환한다.")
    void syncLeagueTeams_unsupportedLeagueCode(LeagueCode leagueCode) throws Exception {
        given(orchService.syncLeagueTeams(leagueCode, SEASON))
                .willThrow(new InvalidLeagueCodeValueException());
        mockMvc.perform(post(LEAGUE_SYNC_URL, leagueCode.name(), SEASON))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_LEAGUE_CODE"))
                .andExpect(jsonPath("$.message").value("유효하지 않은 리그 코드입니다."));
        verify(orchService).syncLeagueTeams(leagueCode, SEASON);
    }

    @ParameterizedTest
    @ValueSource(ints = {2025, 2027})
    @DisplayName("서비스가 유효하지 않은 시즌으로 판단하면 400 응답을 반환한다.")
    void syncLeagueTeams_invalidSeason(int season) throws Exception {
        given(orchService.syncLeagueTeams(LeagueCode.EPL, season))
                .willThrow(new InvalidSeasonException());
        mockMvc.perform(post(LEAGUE_SYNC_URL, "EPL", season))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_SEASON"))
                .andExpect(jsonPath("$.message").value("유효하지 않은 시즌입니다."));
        verify(orchService).syncLeagueTeams(LeagueCode.EPL, season);
    }

    @ParameterizedTest
    @ValueSource(strings = {"abc", "2026.5", "null"})
    @DisplayName("시즌 타입 변환에 실패하면 400 응답을 반환한다.")
    void syncLeagueTeams_invalidSeasonType(String season) throws Exception {
        mockMvc.perform(post(LEAGUE_SYNC_URL, "EPL", season))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_PARAMETER_TYPE"));
        verifyNoInteractions(orchService);
    }

    @Test
    @DisplayName("리그 동기화 외부 API 오류는 502 응답을 반환한다.")
    void syncLeagueTeams_externalApiError() throws Exception {
        given(orchService.syncLeagueTeams(LeagueCode.EPL, SEASON))
                .willThrow(new ApiFootballResponseException());
        mockMvc.perform(post(LEAGUE_SYNC_URL, "EPL", SEASON))
                .andExpect(status().isBadGateway())
                .andExpect(jsonPath("$.code").value("API_FOOTBALL_RESPONSE_ERROR"))
                .andExpect(jsonPath("$.message").value("외부 축구 API에서 오류가 발생했습니다."));
        verify(orchService).syncLeagueTeams(LeagueCode.EPL, SEASON);
    }

    @Test
    @DisplayName("리그 동기화 외부 API 응답 검증 실패는 502 응답을 반환한다.")
    void syncLeagueTeams_invalidExternalResponse() throws Exception {
        given(orchService.syncLeagueTeams(LeagueCode.EPL, SEASON))
                .willThrow(new InvalidApiFootballResponseException());
        mockMvc.perform(post(LEAGUE_SYNC_URL, "EPL", SEASON))
                .andExpect(status().isBadGateway())
                .andExpect(jsonPath("$.code").value("INVALID_API_FOOTBALL_RESPONSE"))
                .andExpect(jsonPath("$.message").value("외부 축구 API의 응답 데이터가 올바르지 않습니다."));
        verify(orchService).syncLeagueTeams(LeagueCode.EPL, SEASON);
    }
}
