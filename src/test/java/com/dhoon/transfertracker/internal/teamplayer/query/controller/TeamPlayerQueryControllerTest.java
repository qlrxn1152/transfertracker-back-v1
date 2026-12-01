package com.dhoon.transfertracker.internal.teamplayer.query.controller;

import com.dhoon.transfertracker.internal.member.repository.MemberRepository;
import com.dhoon.transfertracker.internal.team.exception.NotFoundTeamException;
import com.dhoon.transfertracker.internal.teamplayer.query.dto.record.TeamPlayerItemResponse;
import com.dhoon.transfertracker.internal.teamplayer.query.dto.record.TeamPlayersResponse;
import com.dhoon.transfertracker.internal.teamplayer.query.service.impl.TeamPlayerQueryOrchestrationService;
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
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(TeamPlayerQueryController.class)
@AutoConfigureMockMvc(addFilters = false)
class TeamPlayerQueryControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private TeamPlayerQueryOrchestrationService
            teamPlayerQueryOrchestrationService;

    @MockitoBean
    private MemberRepository memberRepository;


    @Test
    @DisplayName("팀 선수단을 조회하면 HTTP 200과 선수 목록을 반환한다")
    void getTeamPlayers_success() throws Exception {

        // given
        Long teamId = 1L;

        TeamPlayersResponse expected = TeamPlayersResponse.create(
                List.of(
                        new TeamPlayerItemResponse(
                                1L,
                                "라이스",
                                "https://media.api-sports.io/football/players/100.png"
                        ),
                        new TeamPlayerItemResponse(
                                2L,
                                "사카",
                                "https://media.api-sports.io/football/players/200.png"
                        )
                )
        );

        given(teamPlayerQueryOrchestrationService.getTeamPlayers(teamId))
                .willReturn(expected);

        // when & then
        mockMvc.perform(get("/api/team-players/{teamId}", teamId))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))

                .andExpect(jsonPath("$.teamPlayerCount").value(2))
                .andExpect(jsonPath("$.teamPlayers").isArray())
                .andExpect(jsonPath("$.teamPlayers.length()").value(2))

                .andExpect(jsonPath("$.teamPlayers[0].playerId").value(1L))
                .andExpect(jsonPath("$.teamPlayers[0].playerName").value("라이스"))
                .andExpect(jsonPath("$.teamPlayers[0].photoUrl")
                        .value(
                                "https://media.api-sports.io/football/players/100.png"
                        ))

                .andExpect(jsonPath("$.teamPlayers[1].playerId").value(2L))
                .andExpect(jsonPath("$.teamPlayers[1].playerName").value("사카"))
                .andExpect(jsonPath("$.teamPlayers[1].photoUrl")
                        .value(
                                "https://media.api-sports.io/football/players/200.png"
                        ));

        verify(teamPlayerQueryOrchestrationService).getTeamPlayers(teamId);
    }


    @Test
    @DisplayName("등록된 선수가 없는 팀은 HTTP 200과 빈 선수 목록을 반환한다")
    void getTeamPlayers_empty() throws Exception {

        // given
        Long teamId = 1L;

        TeamPlayersResponse expected =
                TeamPlayersResponse.create(List.of());

        given(teamPlayerQueryOrchestrationService.getTeamPlayers(teamId))
                .willReturn(expected);

        // when & then
        mockMvc.perform(get("/api/team-players/{teamId}", teamId))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(
                        MediaType.APPLICATION_JSON
                ))
                .andExpect(jsonPath("$.teamPlayers").isArray())
                .andExpect(jsonPath("$.teamPlayers").isEmpty())
                .andExpect(jsonPath("$.teamPlayerCount").value(0));

        verify(teamPlayerQueryOrchestrationService)
                .getTeamPlayers(teamId);
    }


    @Test
    @DisplayName("존재하지 않는 팀을 조회하면 HTTP 404를 반환한다")
    void getTeamPlayers_notFoundTeam() throws Exception {
        // given
        Long teamId = 999L;

        given(teamPlayerQueryOrchestrationService.getTeamPlayers(teamId))
                .willThrow(new NotFoundTeamException());

        // when & then
        mockMvc.perform(get("/api/team-players/{teamId}", teamId))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.code").value("TEAM_NOT_FOUND"))
                .andExpect(jsonPath("$.message").value("존재하지 않는 팀입니다."));

        verify(teamPlayerQueryOrchestrationService).getTeamPlayers(teamId);
    }


    @ParameterizedTest
    @ValueSource(longs = {0L, -1L, -100L})
    @DisplayName("팀 ID가 0 또는 음수이면 HTTP 400을 반환한다")
    void getTeamPlayers_invalidTeamId(Long teamId)
            throws Exception {

        // when & then
        mockMvc.perform(get("/api/team-players/{teamId}", teamId))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_PARAMETER_VALUE"))
                .andExpect(jsonPath("$.message").value("잘못된 파라미터 값입니다."));

        verifyNoInteractions(teamPlayerQueryOrchestrationService);
    }


    @ParameterizedTest
    @ValueSource(strings = {
            "abc",
            "null",
            "1.5",
            "9223372036854775808"
    })
    @DisplayName("팀 ID의 타입 변환에 실패하면 HTTP 400을 반환한다")
    void getTeamPlayers_invalidParameterType(String teamId)
            throws Exception {

        // when & then
        mockMvc.perform(get("/api/team-players/{teamId}", teamId))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.code").value("INVALID_PARAMETER_TYPE"))
                .andExpect(jsonPath("$.message").value("잘못된 파라미터 타입입니다."));

        verifyNoInteractions(teamPlayerQueryOrchestrationService);
    }
}