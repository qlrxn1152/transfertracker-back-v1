package com.dhoon.transfertracker.internal.player.query.controller;

import com.dhoon.transfertracker.internal.member.repository.MemberRepository;
import com.dhoon.transfertracker.internal.player.domain.Player;
import com.dhoon.transfertracker.internal.player.exception.NotFoundPlayerException;
import com.dhoon.transfertracker.internal.player.query.dto.record.PlayerItemResponse;
import com.dhoon.transfertracker.internal.player.query.dto.response.PlayerItemResponseDto;
import com.dhoon.transfertracker.internal.player.query.service.impl.PlayerQueryOrchestrationService;
import com.dhoon.transfertracker.internal.team.domain.Team;
import com.dhoon.transfertracker.internal.teamplayer.domain.TeamPlayer;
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

import static org.mockito.BDDMockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(PlayerQueryController.class)
@AutoConfigureMockMvc(addFilters = false)
class PlayerQueryControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private PlayerQueryOrchestrationService playerQueryOrchestrationService;

    @MockitoBean
    private MemberRepository memberRepository;


    @Test
    @DisplayName("소속 팀이 존재하는 선수를 조회하면 HTTP 200과 선수 정보를 반환한다")
    void getPlayer_successWithTeam() throws Exception {

        // given
        Long playerId = 1L;

        Player player = mock(Player.class);
        Team team = mock(Team.class);

        TeamPlayer teamPlayer = TeamPlayer.of(team, player);

        given(player.getId()).willReturn(playerId);
        given(player.getDisplayName()).willReturn("브루노 페르난데스");
        given(player.getApiFootballId()).willReturn(111L);

        given(team.getDisplayName()).willReturn("맨체스터 유나이티드");

        PlayerItemResponse expected = PlayerItemResponse.fromTeamPlayer(teamPlayer);

        given(playerQueryOrchestrationService.getPlayer(playerId))
                .willReturn(expected);

        // when & then
        mockMvc.perform(get("/api/players/{playerId}", playerId))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.playerId").value(1L))
                .andExpect(jsonPath("$.playerName").value("브루노 페르난데스"))
                .andExpect(jsonPath("$.playerPhotoUrl").value("https://media.api-sports.io/football/players/111.png"))
                .andExpect(jsonPath("$.team.teamName").value("맨체스터 유나이티드"));

        verify(playerQueryOrchestrationService).getPlayer(playerId);
    }


    @Test
    @DisplayName("소속 팀이 존재하지 않는 선수도 정상적으로 조회할 수 있다")
    void getPlayer_successWithoutTeam() throws Exception {
        // given
        Long playerId = 1L;

        Player player = mock(Player.class);

        given(player.getId()).willReturn(playerId);
        given(player.getDisplayName()).willReturn("Bruno Fernandes");
        given(player.getApiFootballId()).willReturn(111L);

        PlayerItemResponse expected = PlayerItemResponse.fromPlayer(player);

        given(playerQueryOrchestrationService.getPlayer(playerId))
                .willReturn(expected);

        // when & then
        mockMvc.perform(get("/api/players/{playerId}", playerId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.playerId").value(1L))
                .andExpect(jsonPath("$.playerName").value("Bruno Fernandes"))
                .andExpect(jsonPath("$.playerPhotoUrl").value("https://media.api-sports.io/football/players/111.png"))
                .andExpect(jsonPath("$.team.teamName").doesNotExist());

        verify(playerQueryOrchestrationService).getPlayer(playerId);
    }


    @Test
    @DisplayName("존재하지 않는 선수를 조회하면 HTTP 404와 에러 정보를 반환한다")
    void getPlayer_notFound() throws Exception {
        // given
        Long playerId = 999L;

        given(playerQueryOrchestrationService.getPlayer(playerId))
                .willThrow(new NotFoundPlayerException());

        // when & then
        mockMvc.perform(get("/api/players/{playerId}", playerId))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("PLAYER_NOT_FOUND"))
                .andExpect(jsonPath("$.message").value("존재하지 않는 선수입니다."));

        verify(playerQueryOrchestrationService).getPlayer(playerId);
    }


    @ParameterizedTest
    @ValueSource(longs = {0L, -1L, -100L})
    @DisplayName("선수 ID가 0 또는 음수이면 HTTP 400을 반환한다")
    void getPlayer_invalidPlayerId(Long playerId) throws Exception {
        // when & then
        mockMvc.perform(get("/api/players/{playerId}", playerId))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_PARAMETER_VALUE"))
                .andExpect(jsonPath("$.message").value("잘못된 파라미터 값입니다."));

        verifyNoInteractions(playerQueryOrchestrationService);
    }


    @ParameterizedTest
    @ValueSource(strings = {"abc", "null", "1.5"})
    @DisplayName("선수 ID의 타입 변환에 실패하면 HTTP 400을 반환한다")
    void getPlayer_invalidParameterType(String playerId) throws Exception {

        // when & then
        mockMvc.perform(get("/api/players/{playerId}", playerId))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_PARAMETER_TYPE"))
                .andExpect(jsonPath("$.message").value("잘못된 파라미터 타입입니다."));

        verifyNoInteractions(playerQueryOrchestrationService);
    }
}