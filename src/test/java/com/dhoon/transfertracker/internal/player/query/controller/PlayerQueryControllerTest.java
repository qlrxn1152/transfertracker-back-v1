package com.dhoon.transfertracker.internal.player.query.controller;

import com.dhoon.transfertracker.internal.member.repository.MemberRepository;
import com.dhoon.transfertracker.internal.player.exception.NotFoundPlayerException;
import com.dhoon.transfertracker.internal.player.query.dto.record.PlayerItemResponse;
import com.dhoon.transfertracker.internal.player.query.dto.record.PlayersResponse;
import com.dhoon.transfertracker.internal.player.query.service.impl.PlayerQueryOrchestrationService;
import com.dhoon.transfertracker.internal.team.domain.LeagueCode;
import com.dhoon.transfertracker.internal.team.query.dto.response.record.TeamSummaryResponseDto;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(PlayerQueryController.class)
@AutoConfigureMockMvc(addFilters = false)
class PlayerQueryControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private PlayerQueryOrchestrationService
            playerQueryOrchestrationService;

    @MockitoBean
    private MemberRepository memberRepository;


    @Test
    @DisplayName("소속 팀이 존재하는 선수를 조회하면 HTTP 200과 선수 정보를 반환한다")
    void getPlayer_successWithTeam() throws Exception {

        // given
        Long playerId = 1L;

        PlayerItemResponse expected = createPlayerWithTeam();

        given(playerQueryOrchestrationService.getPlayer(playerId))
                .willReturn(expected);

        // when & then
        mockMvc.perform(get("/api/players/{playerId}", playerId))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(
                        MediaType.APPLICATION_JSON
                ))
                .andExpect(jsonPath("$.playerId").value(1L))
                .andExpect(jsonPath("$.playerName")
                        .value("Bruno Fernandes"))
                .andExpect(jsonPath("$.playerPhotoUrl").value(
                        "https://media.api-sports.io/football/players/111.png"
                ))
                .andExpect(jsonPath("$.team.teamId").value(10L))
                .andExpect(jsonPath("$.team.teamName")
                        .value("맨체스터 유나이티드"))
                .andExpect(jsonPath("$.team.logoUrl").value(
                        "https://media.api-sports.io/football/teams/33.png"
                ));

        verify(playerQueryOrchestrationService)
                .getPlayer(playerId);
    }


    @Test
    @DisplayName("소속 팀이 존재하지 않는 선수도 정상적으로 조회할 수 있다")
    void getPlayer_successWithoutTeam() throws Exception {

        // given
        PlayerItemResponse expected = createPlayerWithoutTeam();

        given(playerQueryOrchestrationService.getPlayer(2L))
                .willReturn(expected);

        // when & then
        mockMvc.perform(get("/api/players/{playerId}", 2L))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.playerId").value(2L))
                .andExpect(jsonPath("$.playerName")
                        .value("Free Agent"))
                .andExpect(jsonPath("$.playerPhotoUrl").value(
                        "https://media.api-sports.io/football/players/222.png"
                ))
                .andExpect(jsonPath("$.team").doesNotExist());

        verify(playerQueryOrchestrationService)
                .getPlayer(2L);
    }


    @Test
    @DisplayName("존재하지 않는 선수를 조회하면 HTTP 404를 반환한다")
    void getPlayer_notFound() throws Exception {

        // given
        Long playerId = 999L;

        given(playerQueryOrchestrationService.getPlayer(playerId))
                .willThrow(new NotFoundPlayerException());

        // when & then
        mockMvc.perform(get("/api/players/{playerId}", playerId))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code")
                        .value("PLAYER_NOT_FOUND"))
                .andExpect(jsonPath("$.message")
                        .value("존재하지 않는 선수입니다."));

        verify(playerQueryOrchestrationService)
                .getPlayer(playerId);
    }


    @ParameterizedTest
    @ValueSource(longs = {0L, -1L, -100L})
    @DisplayName("선수 ID가 0 또는 음수이면 HTTP 400을 반환한다")
    void getPlayer_invalidPlayerId(Long playerId)
            throws Exception {

        // when & then
        mockMvc.perform(get("/api/players/{playerId}", playerId))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code")
                        .value("INVALID_PARAMETER_VALUE"))
                .andExpect(jsonPath("$.message")
                        .value("잘못된 파라미터 값입니다."));

        verifyNoInteractions(playerQueryOrchestrationService);
    }


    @ParameterizedTest
    @ValueSource(strings = {"abc", "null", "1.5"})
    @DisplayName("선수 ID의 타입 변환에 실패하면 HTTP 400을 반환한다")
    void getPlayer_invalidParameterType(String playerId)
            throws Exception {

        // when & then
        mockMvc.perform(get("/api/players/{playerId}", playerId))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code")
                        .value("INVALID_PARAMETER_TYPE"))
                .andExpect(jsonPath("$.message")
                        .value("잘못된 파라미터 타입입니다."));

        verifyNoInteractions(playerQueryOrchestrationService);
    }


    @Test
    @DisplayName("조회 파라미터를 생략하면 기본값으로 선수 목록을 조회한다")
    void getPlayers_defaultParameters() throws Exception {

        // given
        PlayerItemResponse player = createPlayerWithTeam();

        PlayersResponse expected = new PlayersResponse(
                List.of(player),
                true,
                false
        );

        given(playerQueryOrchestrationService.getPlayers(
                0, "", null, null
        )).willReturn(expected);

        // when & then
        mockMvc.perform(get("/api/players"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(
                        MediaType.APPLICATION_JSON
                ))
                .andExpect(jsonPath("$.players").isArray())
                .andExpect(jsonPath("$.players.length()").value(1))
                .andExpect(jsonPath("$.players[0].playerId")
                        .value(1L))
                .andExpect(jsonPath("$.players[0].playerName")
                        .value("Bruno Fernandes"))
                .andExpect(jsonPath("$.players[0].playerPhotoUrl")
                        .value(
                                "https://media.api-sports.io/football/players/111.png"
                        ))
                .andExpect(jsonPath("$.players[0].team.teamId")
                        .value(10L))
                .andExpect(jsonPath("$.players[0].team.teamName")
                        .value("맨체스터 유나이티드"))
                .andExpect(jsonPath("$.players[0].team.logoUrl")
                        .value(
                                "https://media.api-sports.io/football/teams/33.png"
                        ))
                .andExpect(jsonPath("$.hasNext").value(true))
                .andExpect(jsonPath("$.hasPrevious").value(false));

        verify(playerQueryOrchestrationService).getPlayers(
                0, "", null, null
        );
    }


    @Test
    @DisplayName("페이지와 검색 조건을 OrchestrationService에 전달한다")
    void getPlayers_withFilters() throws Exception {

        // given
        PlayersResponse expected = new PlayersResponse(
                List.of(createPlayerWithTeam()),
                false,
                true
        );

        given(playerQueryOrchestrationService.getPlayers(
                2, "Bruno", LeagueCode.EPL, 10L
        )).willReturn(expected);

        // when & then
        mockMvc.perform(get("/api/players")
                        .param("page", "2")
                        .param("keyWord", "Bruno")
                        .param("leagueCode", "EPL")
                        .param("teamId", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.players.length()").value(1))
                .andExpect(jsonPath("$.players[0].playerId")
                        .value(1L))
                .andExpect(jsonPath("$.hasNext").value(false))
                .andExpect(jsonPath("$.hasPrevious").value(true));

        verify(playerQueryOrchestrationService).getPlayers(
                2, "Bruno", LeagueCode.EPL, 10L
        );
    }


    @Test
    @DisplayName("리그만 선택하여 선수 목록을 조회할 수 있다")
    void getPlayers_onlyLeagueFilter() throws Exception {

        // given
        PlayersResponse expected =
                new PlayersResponse(List.of(), false, false);

        given(playerQueryOrchestrationService.getPlayers(
                0, "", LeagueCode.EPL, null
        )).willReturn(expected);

        // when & then
        mockMvc.perform(get("/api/players")
                        .param("leagueCode", "EPL"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.players").isEmpty());

        verify(playerQueryOrchestrationService).getPlayers(
                0, "", LeagueCode.EPL, null
        );
    }


    @Test
    @DisplayName("팀만 선택하여 선수 목록을 조회할 수 있다")
    void getPlayers_onlyTeamFilter() throws Exception {

        // given
        PlayersResponse expected =
                new PlayersResponse(List.of(), false, false);

        given(playerQueryOrchestrationService.getPlayers(
                0, "", null, 10L
        )).willReturn(expected);

        // when & then
        mockMvc.perform(get("/api/players")
                        .param("teamId", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.players").isEmpty());

        verify(playerQueryOrchestrationService).getPlayers(
                0, "", null, 10L
        );
    }


    @Test
    @DisplayName("소속 팀이 없는 선수도 선수 목록 응답에 포함한다")
    void getPlayers_withoutTeam() throws Exception {

        // given
        PlayersResponse expected = new PlayersResponse(
                List.of(
                        createPlayerWithTeam(),
                        createPlayerWithoutTeam()
                ),
                false,
                false
        );

        given(playerQueryOrchestrationService.getPlayers(
                0, "", null, null
        )).willReturn(expected);

        // when & then
        mockMvc.perform(get("/api/players"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.players.length()").value(2))
                .andExpect(jsonPath("$.players[0].team.teamName")
                        .value("맨체스터 유나이티드"))
                .andExpect(jsonPath("$.players[1].playerId")
                        .value(2L))
                .andExpect(jsonPath("$.players[1].playerName")
                        .value("Free Agent"))
                .andExpect(jsonPath("$.players[1].team")
                        .doesNotExist());

        verify(playerQueryOrchestrationService).getPlayers(
                0, "", null, null
        );
    }


    @Test
    @DisplayName("검색 결과가 없으면 HTTP 200과 빈 배열을 반환한다")
    void getPlayers_empty() throws Exception {

        // given
        PlayersResponse expected =
                new PlayersResponse(List.of(), false, false);

        given(playerQueryOrchestrationService.getPlayers(
                0, "UnknownPlayer", null, null
        )).willReturn(expected);

        // when & then
        mockMvc.perform(get("/api/players")
                        .param("keyWord", "UnknownPlayer"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.players").isArray())
                .andExpect(jsonPath("$.players").isEmpty())
                .andExpect(jsonPath("$.hasNext").value(false))
                .andExpect(jsonPath("$.hasPrevious").value(false));

        verify(playerQueryOrchestrationService).getPlayers(
                0, "UnknownPlayer", null, null
        );
    }


    @Test
    @DisplayName("검색어의 정규화는 Controller가 아닌 OrchestrationService에 위임한다")
    void getPlayers_passRawKeyWord() throws Exception {

        // given
        String keyWord = "  Bruno  ";

        PlayersResponse expected =
                new PlayersResponse(List.of(), false, false);

        given(playerQueryOrchestrationService.getPlayers(
                0, keyWord, null, null
        )).willReturn(expected);

        // when & then
        mockMvc.perform(get("/api/players")
                        .param("keyWord", keyWord))
                .andExpect(status().isOk());

        verify(playerQueryOrchestrationService).getPlayers(
                0, keyWord, null, null
        );
    }


    @ParameterizedTest
    @ValueSource(ints = {29, 30})
    @DisplayName("검색어 길이가 최대 허용 범위 이내이면 정상적으로 조회한다")
    void getPlayers_validKeyWordLength(int length)
            throws Exception {

        // given
        String keyWord = "a".repeat(length);

        PlayersResponse expected =
                new PlayersResponse(List.of(), false, false);

        given(playerQueryOrchestrationService.getPlayers(
                0, keyWord, null, null
        )).willReturn(expected);

        // when & then
        mockMvc.perform(get("/api/players")
                        .param("keyWord", keyWord))
                .andExpect(status().isOk());

        verify(playerQueryOrchestrationService).getPlayers(
                0, keyWord, null, null
        );
    }


    @ParameterizedTest
    @ValueSource(ints = {31, 100})
    @DisplayName("검색어가 30자를 초과하면 HTTP 400을 반환한다")
    void getPlayers_invalidKeyWordLength(int length)
            throws Exception {

        // given
        String keyWord = "a".repeat(length);

        // when & then
        mockMvc.perform(get("/api/players")
                        .param("keyWord", keyWord))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code")
                        .value("INVALID_PARAMETER_VALUE"))
                .andExpect(jsonPath("$.message")
                        .value("잘못된 파라미터 값입니다."));

        verifyNoInteractions(playerQueryOrchestrationService);
    }


    @ParameterizedTest
    @ValueSource(ints = {-1, -100})
    @DisplayName("페이지가 음수이면 HTTP 400을 반환한다")
    void getPlayers_invalidPage(int page) throws Exception {

        // when & then
        mockMvc.perform(get("/api/players")
                        .param("page", String.valueOf(page)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code")
                        .value("INVALID_PARAMETER_VALUE"))
                .andExpect(jsonPath("$.message")
                        .value("잘못된 파라미터 값입니다."));

        verifyNoInteractions(playerQueryOrchestrationService);
    }


    @ParameterizedTest
    @ValueSource(strings = {"abc", "1.5", "2147483648"})
    @DisplayName("페이지 타입 변환에 실패하면 HTTP 400을 반환한다")
    void getPlayers_invalidPageType(String page)
            throws Exception {

        // when & then
        mockMvc.perform(get("/api/players")
                        .param("page", page))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code")
                        .value("INVALID_PARAMETER_TYPE"))
                .andExpect(jsonPath("$.message")
                        .value("잘못된 파라미터 타입입니다."));

        verifyNoInteractions(playerQueryOrchestrationService);
    }


    @ParameterizedTest
    @ValueSource(strings = {"INVALID_LEAGUE", "123"})
    @DisplayName("지원하지 않는 LeagueCode를 전달하면 HTTP 400을 반환한다")
    void getPlayers_invalidLeagueCode(String leagueCode)
            throws Exception {

        // when & then
        mockMvc.perform(get("/api/players")
                        .param("leagueCode", leagueCode))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code")
                        .value("INVALID_PARAMETER_TYPE"))
                .andExpect(jsonPath("$.message")
                        .value("잘못된 파라미터 타입입니다."));

        verifyNoInteractions(playerQueryOrchestrationService);
    }


    @ParameterizedTest
    @ValueSource(longs = {0L, -1L, -100L})
    @DisplayName("팀 ID가 0 또는 음수이면 HTTP 400을 반환한다")
    void getPlayers_invalidTeamId(Long teamId)
            throws Exception {

        // when & then
        mockMvc.perform(get("/api/players")
                        .param("teamId", String.valueOf(teamId)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code")
                        .value("INVALID_PARAMETER_VALUE"))
                .andExpect(jsonPath("$.message")
                        .value("잘못된 파라미터 값입니다."));

        verifyNoInteractions(playerQueryOrchestrationService);
    }


    @ParameterizedTest
    @ValueSource(strings = {
            "abc",
            "1.5",
            "9223372036854775808"
    })
    @DisplayName("팀 ID의 타입 변환에 실패하면 HTTP 400을 반환한다")
    void getPlayers_invalidTeamIdType(String teamId)
            throws Exception {

        // when & then
        mockMvc.perform(get("/api/players")
                        .param("teamId", teamId))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code")
                        .value("INVALID_PARAMETER_TYPE"))
                .andExpect(jsonPath("$.message")
                        .value("잘못된 파라미터 타입입니다."));

        verifyNoInteractions(playerQueryOrchestrationService);
    }


    private PlayerItemResponse createPlayerWithTeam() {

        TeamSummaryResponseDto team = new TeamSummaryResponseDto(
                10L,
                "맨체스터 유나이티드",
                "https://media.api-sports.io/football/teams/33.png"
        );

        return new PlayerItemResponse(
                1L,
                "Bruno Fernandes",
                "https://media.api-sports.io/football/players/111.png",
                team
        );
    }


    private PlayerItemResponse createPlayerWithoutTeam() {

        return new PlayerItemResponse(
                2L,
                "Free Agent",
                "https://media.api-sports.io/football/players/222.png",
                null
        );
    }
}