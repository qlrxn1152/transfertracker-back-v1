package com.dhoon.transfertracker.internal.teamplayer.sync.controller;

import com.dhoon.transfertracker.external.football.exception.ApiFootballResponseException;
import com.dhoon.transfertracker.external.football.exception.InvalidApiFootballResponseException;
import com.dhoon.transfertracker.internal.member.repository.MemberRepository;
import com.dhoon.transfertracker.internal.sync.teamplayer.controller.TeamPlayerSyncController;
import com.dhoon.transfertracker.internal.teamplayer.exception.NationalTeamAssignmentException;
import com.dhoon.transfertracker.internal.sync.teamplayer.dto.record.TeamPlayerSaveResponse;
import com.dhoon.transfertracker.internal.sync.teamplayer.dto.record.TeamPlayersSaveResponse;
import com.dhoon.transfertracker.internal.sync.teamplayer.service.impl.TeamPlayerSyncOrchestrationService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.BDDMockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(TeamPlayerSyncController.class)
@AutoConfigureMockMvc(addFilters = false)
class TeamPlayerSyncControllerTest {

    private static final String REQUEST_URL =
            "/api/admin/sync/team-players/{teamApiId}";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private TeamPlayerSyncOrchestrationService
            teamPlayerSyncOrchestrationService;

    @MockitoBean
    private MemberRepository memberRepository;


    // =========================================
    // 정상적인 선수단 동기화
    // =========================================

    @Test
    @DisplayName("팀 선수단을 동기화하면 HTTP 201과 저장된 선수 목록을 반환한다")
    void saveTeamPlayers_success() throws Exception {

        // given
        Long teamApiId = 42L;

        TeamPlayersSaveResponse expected =
                TeamPlayersSaveResponse.create(
                        List.of(
                                new TeamPlayerSaveResponse(
                                        1L,
                                        "사카",
                                        10L,
                                        "아스널"
                                ),
                                new TeamPlayerSaveResponse(
                                        2L,
                                        "라이스",
                                        10L,
                                        "아스널"
                                )
                        )
                );

        given(teamPlayerSyncOrchestrationService
                .syncTeamPlayers(teamApiId))
                .willReturn(expected);

        // when & then
        mockMvc.perform(post(REQUEST_URL, teamApiId))
                .andExpect(status().isCreated())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))

                .andExpect(jsonPath("$.players").isArray())
                .andExpect(jsonPath("$.players.length()").value(2))

                .andExpect(jsonPath("$.players[0].playerId")
                        .value(1L))
                .andExpect(jsonPath("$.players[0].playerName")
                        .value("사카"))
                .andExpect(jsonPath("$.players[0].teamId")
                        .value(10L))
                .andExpect(jsonPath("$.players[0].teamName")
                        .value("아스널"))

                .andExpect(jsonPath("$.players[1].playerId")
                        .value(2L))
                .andExpect(jsonPath("$.players[1].playerName")
                        .value("라이스"))
                .andExpect(jsonPath("$.players[1].teamId")
                        .value(10L))
                .andExpect(jsonPath("$.players[1].teamName")
                        .value("아스널"));

        verify(teamPlayerSyncOrchestrationService, times(1))
                .syncTeamPlayers(teamApiId);
    }


    @Test
    @DisplayName("선수가 한 명인 선수단도 정상적으로 동기화할 수 있다")
    void saveTeamPlayers_singlePlayer() throws Exception {

        // given
        Long teamApiId = 42L;

        TeamPlayersSaveResponse expected =
                TeamPlayersSaveResponse.create(
                        List.of(
                                new TeamPlayerSaveResponse(
                                        1L,
                                        "Saka",
                                        10L,
                                        "Arsenal"
                                )
                        )
                );

        given(teamPlayerSyncOrchestrationService
                .syncTeamPlayers(teamApiId))
                .willReturn(expected);

        // when & then
        mockMvc.perform(post(REQUEST_URL, teamApiId))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.players").isArray())
                .andExpect(jsonPath("$.players.length()").value(1))
                .andExpect(jsonPath("$.players[0].playerId")
                        .value(1L))
                .andExpect(jsonPath("$.players[0].playerName")
                        .value("Saka"))
                .andExpect(jsonPath("$.players[0].teamId")
                        .value(10L))
                .andExpect(jsonPath("$.players[0].teamName")
                        .value("Arsenal"));

        verify(teamPlayerSyncOrchestrationService)
                .syncTeamPlayers(teamApiId);
    }


    // =========================================
    // 요청 파라미터 검증
    // =========================================

    @ParameterizedTest
    @ValueSource(longs = {0L, -1L, -100L})
    @DisplayName("팀 API ID가 0 또는 음수이면 HTTP 400을 반환한다")
    void saveTeamPlayers_invalidTeamApiId(Long teamApiId)
            throws Exception {

        // when & then
        mockMvc.perform(post(REQUEST_URL, teamApiId))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code")
                        .value("INVALID_PARAMETER_VALUE"))
                .andExpect(jsonPath("$.message")
                        .value("잘못된 파라미터 값입니다."));

        verifyNoInteractions(
                teamPlayerSyncOrchestrationService
        );
    }


    @ParameterizedTest
    @ValueSource(strings = {
            "abc",
            "null",
            "1.5",
            "9223372036854775808"
    })
    @DisplayName("팀 API ID 타입 변환에 실패하면 HTTP 400을 반환한다")
    void saveTeamPlayers_invalidParameterType(String teamApiId)
            throws Exception {

        // when & then
        mockMvc.perform(post(REQUEST_URL, teamApiId))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code")
                        .value("INVALID_PARAMETER_TYPE"))
                .andExpect(jsonPath("$.message")
                        .value("잘못된 파라미터 타입입니다."));

        verifyNoInteractions(
                teamPlayerSyncOrchestrationService
        );
    }


    // =========================================
    // 외부 API 예외
    // =========================================

    @Test
    @DisplayName("외부 API에서 오류를 반환하면 HTTP 502를 반환한다")
    void saveTeamPlayers_apiError() throws Exception {

        // given
        Long teamApiId = 42L;

        given(teamPlayerSyncOrchestrationService
                .syncTeamPlayers(teamApiId))
                .willThrow(new ApiFootballResponseException());

        // when & then
        mockMvc.perform(post(REQUEST_URL, teamApiId))
                .andExpect(status().isBadGateway())
                .andExpect(jsonPath("$.code")
                        .value("API_FOOTBALL_RESPONSE_ERROR"))
                .andExpect(jsonPath("$.message")
                        .value("외부 축구 API에서 오류가 발생했습니다."));

        verify(teamPlayerSyncOrchestrationService)
                .syncTeamPlayers(teamApiId);
    }


    @Test
    @DisplayName("외부 API 응답이 유효하지 않으면 HTTP 502를 반환한다")
    void saveTeamPlayers_invalidApiResponse() throws Exception {

        // given
        Long teamApiId = 42L;

        given(teamPlayerSyncOrchestrationService
                .syncTeamPlayers(teamApiId))
                .willThrow(
                        new InvalidApiFootballResponseException()
                );

        // when & then
        mockMvc.perform(post(REQUEST_URL, teamApiId))
                .andExpect(status().isBadGateway())
                .andExpect(jsonPath("$.code")
                        .value("INVALID_API_FOOTBALL_RESPONSE"))
                .andExpect(jsonPath("$.message")
                        .value("외부 축구 API의 응답 데이터가 올바르지 않습니다."));

        verify(teamPlayerSyncOrchestrationService)
                .syncTeamPlayers(teamApiId);
    }


    // =========================================
    // 비즈니스 예외
    // =========================================

    @Test
    @DisplayName("국가대표팀을 소속 클럽으로 동기화하면 HTTP 400을 반환한다")
    void saveTeamPlayers_nationalTeam() throws Exception {

        // given
        Long teamApiId = 10L;

        given(teamPlayerSyncOrchestrationService
                .syncTeamPlayers(teamApiId))
                .willThrow(
                        new NationalTeamAssignmentException()
                );

        // when & then
        mockMvc.perform(post(REQUEST_URL, teamApiId))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code")
                        .value("TEAM_PLAYER_NATIONAL_TEAM_NOT_ALLOWED"))
                .andExpect(jsonPath("$.message")
                        .value("국가대표팀은 선수의 소속 클럽으로 지정할 수 없습니다."));

        verify(teamPlayerSyncOrchestrationService)
                .syncTeamPlayers(teamApiId);
    }
}