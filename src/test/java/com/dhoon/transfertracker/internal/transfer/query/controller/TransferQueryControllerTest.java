package com.dhoon.transfertracker.internal.transfer.query.controller;

import com.dhoon.transfertracker.internal.member.repository.MemberRepository;
import com.dhoon.transfertracker.internal.player.exception.NotFoundPlayerException;
import com.dhoon.transfertracker.internal.team.domain.LeagueCode;
import com.dhoon.transfertracker.internal.team.exception.NotFoundTeamException;
import com.dhoon.transfertracker.internal.transfer.exception.NotFoundTransferException;
import com.dhoon.transfertracker.internal.transfer.query.dto.record.AllTransfersDetails;
import com.dhoon.transfertracker.internal.transfer.query.dto.record.PlayerTransferItem;
import com.dhoon.transfertracker.internal.transfer.query.dto.record.PlayerTransfers;
import com.dhoon.transfertracker.internal.transfer.query.dto.record.TransferDetail;
import com.dhoon.transfertracker.internal.transfer.query.service.impl.TransferQueryOrchestrationService;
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

import java.time.LocalDate;
import java.util.List;

import static org.mockito.BDDMockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(TransferQueryController.class)
@AutoConfigureMockMvc(addFilters = false)
class TransferQueryControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private TransferQueryOrchestrationService
            transferQueryOrchestrationService;

    @MockitoBean
    private MemberRepository memberRepository;

    private static final String BASE_URL = "/api/transfers";

    private static final LocalDate TRANSFER_DATE =
            LocalDate.of(2026, 7, 1);


    // ================================================
    // getPlayerTransfers
    // ================================================

    @Test
    @DisplayName("선수의 이적 기록을 조회하면 HTTP 200과 이적 정보를 반환한다")
    void getPlayerTransfers_success() throws Exception {

        // given
        Long playerId = 1L;

        PlayerTransfers expected = new PlayerTransfers(
                "Saka",
                List.of(createPlayerTransferItem())
        );

        given(transferQueryOrchestrationService
                .getPlayerTransfers(playerId))
                .willReturn(expected);

        // when & then
        mockMvc.perform(
                        get(BASE_URL + "/player/{playerId}", playerId)
                )
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(
                        MediaType.APPLICATION_JSON
                ))
                .andExpect(jsonPath("$.playerName").value("Saka"))
                .andExpect(jsonPath("$.transfers").isArray())
                .andExpect(jsonPath("$.transfers.length()").value(1))
                .andExpect(jsonPath("$.transfers[0].inTeamId").value(10L))
                .andExpect(jsonPath("$.transfers[0].inTeamName").value("Chelsea"))
                .andExpect(jsonPath("$.transfers[0].outTeamId").value(20L))
                .andExpect(jsonPath("$.transfers[0].outTeamName").value("Arsenal"))
                .andExpect(jsonPath("$.transfers[0].date").value("2026-07-01"))
                .andExpect(jsonPath("$.transfers[0].type").value("Loan"));

        verify(transferQueryOrchestrationService)
                .getPlayerTransfers(playerId);
    }


    @Test
    @DisplayName("이적 기록이 없는 선수는 HTTP 200과 빈 배열을 반환한다")
    void getPlayerTransfers_emptyTransfers() throws Exception {

        // given
        Long playerId = 1L;

        PlayerTransfers expected =
                new PlayerTransfers("Saka", List.of());

        given(transferQueryOrchestrationService
                .getPlayerTransfers(playerId))
                .willReturn(expected);

        // when & then
        mockMvc.perform(
                        get(BASE_URL + "/player/{playerId}", playerId)
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.playerName").value("Saka"))
                .andExpect(jsonPath("$.transfers").isArray())
                .andExpect(jsonPath("$.transfers").isEmpty());

        verify(transferQueryOrchestrationService)
                .getPlayerTransfers(playerId);
    }


    @Test
    @DisplayName("여러 이적 기록을 기존 순서대로 JSON 배열에 반환한다")
    void getPlayerTransfers_multipleTransfers() throws Exception {

        // given
        Long playerId = 1L;

        PlayerTransferItem latest = createPlayerTransferItem();

        PlayerTransferItem oldest = new PlayerTransferItem(
                20L,
                "Arsenal",
                30L,
                "Liverpool",
                LocalDate.of(2024, 7, 1),
                "Free"
        );

        PlayerTransfers expected = new PlayerTransfers(
                "Saka",
                List.of(latest, oldest)
        );

        given(transferQueryOrchestrationService
                .getPlayerTransfers(playerId))
                .willReturn(expected);

        // when & then
        mockMvc.perform(
                        get(BASE_URL + "/player/{playerId}", playerId)
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.transfers.length()").value(2))
                .andExpect(jsonPath("$.transfers[0].date").value("2026-07-01"))
                .andExpect(jsonPath("$.transfers[0].type").value("Loan"))
                .andExpect(jsonPath("$.transfers[1].date").value("2024-07-01"))
                .andExpect(jsonPath("$.transfers[1].type").value("Free"));

        verify(transferQueryOrchestrationService)
                .getPlayerTransfers(playerId);
    }


    @Test
    @DisplayName("존재하지 않는 선수를 조회하면 HTTP 404를 반환한다")
    void getPlayerTransfers_notFoundPlayer() throws Exception {

        // given
        Long playerId = 999L;

        given(transferQueryOrchestrationService
                .getPlayerTransfers(playerId))
                .willThrow(new NotFoundPlayerException());

        // when & then
        mockMvc.perform(
                        get(BASE_URL + "/player/{playerId}", playerId)
                )
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("PLAYER_NOT_FOUND"))
                .andExpect(jsonPath("$.message")
                        .value("존재하지 않는 선수입니다."));

        verify(transferQueryOrchestrationService)
                .getPlayerTransfers(playerId);
    }


    @ParameterizedTest
    @ValueSource(longs = {0L, -1L, -100L})
    @DisplayName("선수 ID가 0 이하이면 HTTP 400을 반환한다")
    void getPlayerTransfers_invalidPlayerId(Long playerId)
            throws Exception {

        // when & then
        mockMvc.perform(
                        get(BASE_URL + "/player/{playerId}", playerId)
                )
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code")
                        .value("INVALID_PARAMETER_VALUE"))
                .andExpect(jsonPath("$.message")
                        .value("잘못된 파라미터 값입니다."));

        verifyNoInteractions(transferQueryOrchestrationService);
    }


    @ParameterizedTest
    @ValueSource(strings = {
            "abc",
            "null",
            "1.5",
            "9223372036854775808"
    })
    @DisplayName("선수 ID 타입 변환에 실패하면 HTTP 400을 반환한다")
    void getPlayerTransfers_invalidParameterType(String playerId)
            throws Exception {

        // when & then
        mockMvc.perform(
                        get(BASE_URL + "/player/{playerId}", playerId)
                )
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code")
                        .value("INVALID_PARAMETER_TYPE"))
                .andExpect(jsonPath("$.message")
                        .value("잘못된 파라미터 타입입니다."));

        verifyNoInteractions(transferQueryOrchestrationService);
    }


    // ================================================
    // getTransfer
    // ================================================

    @Test
    @DisplayName("이적 상세 조회 시 HTTP 200과 상세 정보를 반환한다")
    void getTransfer_success() throws Exception {

        // given
        Long transferId = 100L;

        TransferDetail expected = createTransferDetail();

        given(transferQueryOrchestrationService.getTransfer(transferId))
                .willReturn(expected);

        // when & then
        mockMvc.perform(get(BASE_URL + "/{transferId}", transferId))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(
                        MediaType.APPLICATION_JSON
                ))
                .andExpect(jsonPath("$.transferId").value(100L))

                .andExpect(jsonPath("$.playerId").value(1L))
                .andExpect(jsonPath("$.playerName").value("Saka"))
                .andExpect(jsonPath("$.playerPhotoUrl").value(
                        "https://media.api-sports.io/football/players/100.png"
                ))

                .andExpect(jsonPath("$.inTeamId").value(10L))
                .andExpect(jsonPath("$.inTeamName").value("Chelsea"))
                .andExpect(jsonPath("$.inTeamPhotoUrl").value(
                        "https://media.api-sports.io/football/teams/49.png"
                ))

                .andExpect(jsonPath("$.outTeamId").value(20L))
                .andExpect(jsonPath("$.outTeamName").value("Arsenal"))
                .andExpect(jsonPath("$.outTeamPhotoUrl").value(
                        "https://media.api-sports.io/football/teams/42.png"
                ))

                .andExpect(jsonPath("$.date").value("2026-07-01"))
                .andExpect(jsonPath("$.type").value("Loan"))

                .andExpect(jsonPath("$.transfer").doesNotExist())
                .andExpect(jsonPath("$.photoUrl").doesNotExist());

        verify(transferQueryOrchestrationService)
                .getTransfer(transferId);
    }


    @Test
    @DisplayName("존재하지 않는 이적 정보를 조회하면 HTTP 404를 반환한다")
    void getTransfer_notFoundTransfer() throws Exception {

        // given
        Long transferId = 999L;

        NotFoundTransferException exception =
                new NotFoundTransferException();

        given(transferQueryOrchestrationService.getTransfer(transferId))
                .willThrow(exception);

        // when & then
        mockMvc.perform(get(BASE_URL + "/{transferId}", transferId))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(
                        exception.getErrorCode().getCode()
                ))
                .andExpect(jsonPath("$.message").value(
                        exception.getErrorCode().getMessage()
                ));

        verify(transferQueryOrchestrationService)
                .getTransfer(transferId);
    }


    @ParameterizedTest
    @ValueSource(longs = {0L, -1L, -100L})
    @DisplayName("이적 ID가 0 이하이면 HTTP 400을 반환한다")
    void getTransfer_invalidTransferId(Long transferId)
            throws Exception {

        // when & then
        mockMvc.perform(get(BASE_URL + "/{transferId}", transferId))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code")
                        .value("INVALID_PARAMETER_VALUE"))
                .andExpect(jsonPath("$.message")
                        .value("잘못된 파라미터 값입니다."));

        verifyNoInteractions(transferQueryOrchestrationService);
    }


    @ParameterizedTest
    @ValueSource(strings = {
            "abc",
            "null",
            "1.5",
            "9223372036854775808"
    })
    @DisplayName("이적 ID 타입 변환에 실패하면 HTTP 400을 반환한다")
    void getTransfer_invalidParameterType(String transferId)
            throws Exception {

        // when & then
        mockMvc.perform(get(BASE_URL + "/{transferId}", transferId))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code")
                        .value("INVALID_PARAMETER_TYPE"))
                .andExpect(jsonPath("$.message")
                        .value("잘못된 파라미터 타입입니다."));

        verifyNoInteractions(transferQueryOrchestrationService);
    }


    // ================================================
    // getTransfers
    // ================================================

    @Test
    @DisplayName("조회 파라미터를 생략하면 기본값으로 전체 이적 정보를 조회한다")
    void getTransfers_defaultParameters() throws Exception {

        // given
        AllTransfersDetails expected =
                createAllTransfersDetails(true, false);

        given(transferQueryOrchestrationService.getTransfers(
                0, "", null, null
        )).willReturn(expected);

        // when & then
        mockMvc.perform(get(BASE_URL))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(
                        MediaType.APPLICATION_JSON
                ))
                .andExpect(jsonPath("$.transfers").isArray())
                .andExpect(jsonPath("$.transfers.length()").value(1))

                .andExpect(jsonPath("$.transfers[0].transferId").value(100L))

                .andExpect(jsonPath("$.transfers[0].playerId").value(1L))
                .andExpect(jsonPath("$.transfers[0].playerName").value("Saka"))
                .andExpect(jsonPath("$.transfers[0].playerPhotoUrl").value(
                        "https://media.api-sports.io/football/players/100.png"
                ))

                .andExpect(jsonPath("$.transfers[0].inTeamId").value(10L))
                .andExpect(jsonPath("$.transfers[0].inTeamName").value("Chelsea"))
                .andExpect(jsonPath("$.transfers[0].inTeamPhotoUrl").value(
                        "https://media.api-sports.io/football/teams/49.png"
                ))

                .andExpect(jsonPath("$.transfers[0].outTeamId").value(20L))
                .andExpect(jsonPath("$.transfers[0].outTeamName").value("Arsenal"))
                .andExpect(jsonPath("$.transfers[0].outTeamPhotoUrl").value(
                        "https://media.api-sports.io/football/teams/42.png"
                ))

                .andExpect(jsonPath("$.transfers[0].date").value("2026-07-01"))
                .andExpect(jsonPath("$.transfers[0].type").value("Loan"))
                .andExpect(jsonPath("$.transfers[0].photoUrl").doesNotExist())

                .andExpect(jsonPath("$.hasNext").value(true))
                .andExpect(jsonPath("$.hasPrevious").value(false));

        verify(transferQueryOrchestrationService).getTransfers(
                0, "", null, null
        );
    }


    @Test
    @DisplayName("페이지, 검색어, 리그 코드, 팀 ID를 모두 전달한다")
    void getTransfers_withFilters() throws Exception {

        // given
        AllTransfersDetails expected =
                createAllTransfersDetails(false, true);

        given(transferQueryOrchestrationService.getTransfers(
                2, "Saka", LeagueCode.EPL, 10L
        )).willReturn(expected);

        // when & then
        mockMvc.perform(get(BASE_URL)
                        .param("page", "2")
                        .param("keyWord", "Saka")
                        .param("leagueCode", "EPL")
                        .param("teamId", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.transfers.length()").value(1))
                .andExpect(jsonPath("$.transfers[0].transferId").value(100L))
                .andExpect(jsonPath("$.hasNext").value(false))
                .andExpect(jsonPath("$.hasPrevious").value(true));

        verify(transferQueryOrchestrationService).getTransfers(
                2, "Saka", LeagueCode.EPL, 10L
        );
    }


    @Test
    @DisplayName("리그 코드만 전달하여 이적 정보를 조회할 수 있다")
    void getTransfers_onlyLeagueFilter() throws Exception {

        // given
        AllTransfersDetails expected =
                createEmptyTransfersDetails();

        given(transferQueryOrchestrationService.getTransfers(
                0, "", LeagueCode.EPL, null
        )).willReturn(expected);

        // when & then
        mockMvc.perform(get(BASE_URL)
                        .param("leagueCode", "EPL"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.transfers").isEmpty());

        verify(transferQueryOrchestrationService).getTransfers(
                0, "", LeagueCode.EPL, null
        );
    }


    @Test
    @DisplayName("팀 ID만 전달하여 이적 정보를 조회할 수 있다")
    void getTransfers_onlyTeamFilter() throws Exception {

        // given
        AllTransfersDetails expected =
                createAllTransfersDetails(false, false);

        given(transferQueryOrchestrationService.getTransfers(
                0, "", null, 10L
        )).willReturn(expected);

        // when & then
        mockMvc.perform(get(BASE_URL)
                        .param("teamId", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.transfers.length()").value(1));

        verify(transferQueryOrchestrationService).getTransfers(
                0, "", null, 10L
        );
    }


    @Test
    @DisplayName("검색어만 전달하여 이적 정보를 조회할 수 있다")
    void getTransfers_onlyKeywordFilter() throws Exception {

        // given
        AllTransfersDetails expected =
                createAllTransfersDetails(false, false);

        given(transferQueryOrchestrationService.getTransfers(
                0, "Saka", null, null
        )).willReturn(expected);

        // when & then
        mockMvc.perform(get(BASE_URL)
                        .param("keyWord", "Saka"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.transfers.length()").value(1));

        verify(transferQueryOrchestrationService).getTransfers(
                0, "Saka", null, null
        );
    }


    @Test
    @DisplayName("검색 결과가 없으면 HTTP 200과 빈 목록을 반환한다")
    void getTransfers_empty() throws Exception {

        // given
        AllTransfersDetails expected =
                createEmptyTransfersDetails();

        given(transferQueryOrchestrationService.getTransfers(
                0, "UnknownPlayer", null, null
        )).willReturn(expected);

        // when & then
        mockMvc.perform(get(BASE_URL)
                        .param("keyWord", "UnknownPlayer"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.transfers").isArray())
                .andExpect(jsonPath("$.transfers").isEmpty())
                .andExpect(jsonPath("$.hasNext").value(false))
                .andExpect(jsonPath("$.hasPrevious").value(false));

        verify(transferQueryOrchestrationService).getTransfers(
                0, "UnknownPlayer", null, null
        );
    }


    @Test
    @DisplayName("검색어 정규화는 OrchestrationService에 위임한다")
    void getTransfers_passRawKeyword() throws Exception {

        // given
        String keyWord = "  Saka  ";

        AllTransfersDetails expected =
                createEmptyTransfersDetails();

        given(transferQueryOrchestrationService.getTransfers(
                0, keyWord, null, null
        )).willReturn(expected);

        // when & then
        mockMvc.perform(get(BASE_URL)
                        .param("keyWord", keyWord))
                .andExpect(status().isOk());

        verify(transferQueryOrchestrationService).getTransfers(
                0, keyWord, null, null
        );
    }


    @Test
    @DisplayName("빈 페이지 파라미터는 기본값 0으로 처리한다")
    void getTransfers_emptyPageParameter() throws Exception {

        // given
        AllTransfersDetails expected =
                createEmptyTransfersDetails();

        given(transferQueryOrchestrationService.getTransfers(
                0, "", null, null
        )).willReturn(expected);

        // when & then
        mockMvc.perform(get(BASE_URL)
                        .param("page", ""))
                .andExpect(status().isOk());

        verify(transferQueryOrchestrationService).getTransfers(
                0, "", null, null
        );
    }


    @ParameterizedTest
    @ValueSource(ints = {-1, -100})
    @DisplayName("페이지 번호가 음수이면 HTTP 400을 반환한다")
    void getTransfers_invalidPage(int page) throws Exception {

        // when & then
        mockMvc.perform(get(BASE_URL)
                        .param("page", String.valueOf(page)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code")
                        .value("INVALID_PARAMETER_VALUE"));

        verifyNoInteractions(transferQueryOrchestrationService);
    }


    @ParameterizedTest
    @ValueSource(strings = {
            "abc",
            "1.5",
            "2147483648"
    })
    @DisplayName("페이지 타입 변환에 실패하면 HTTP 400을 반환한다")
    void getTransfers_invalidPageType(String page)
            throws Exception {

        // when & then
        mockMvc.perform(get(BASE_URL)
                        .param("page", page))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code")
                        .value("INVALID_PARAMETER_TYPE"));

        verifyNoInteractions(transferQueryOrchestrationService);
    }


    @ParameterizedTest
    @ValueSource(strings = {
            "INVALID_LEAGUE",
            "123"
    })
    @DisplayName("유효하지 않은 리그 코드를 전달하면 HTTP 400을 반환한다")
    void getTransfers_invalidLeagueCode(String leagueCode)
            throws Exception {

        // when & then
        mockMvc.perform(get(BASE_URL)
                        .param("leagueCode", leagueCode))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code")
                        .value("INVALID_PARAMETER_TYPE"));

        verifyNoInteractions(transferQueryOrchestrationService);
    }


    @ParameterizedTest
    @ValueSource(longs = {0L, -1L, -100L})
    @DisplayName("선택적 팀 ID가 0 이하이면 HTTP 400을 반환한다")
    void getTransfers_invalidTeamId(Long teamId)
            throws Exception {

        // when & then
        mockMvc.perform(get(BASE_URL)
                        .param("teamId", String.valueOf(teamId)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code")
                        .value("INVALID_PARAMETER_VALUE"));

        verifyNoInteractions(transferQueryOrchestrationService);
    }


    @ParameterizedTest
    @ValueSource(strings = {
            "abc",
            "null",
            "1.5",
            "9223372036854775808"
    })
    @DisplayName("팀 ID 타입 변환에 실패하면 HTTP 400을 반환한다")
    void getTransfers_invalidTeamIdType(String teamId)
            throws Exception {

        // when & then
        mockMvc.perform(get(BASE_URL)
                        .param("teamId", teamId))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code")
                        .value("INVALID_PARAMETER_TYPE"));

        verifyNoInteractions(transferQueryOrchestrationService);
    }


    // ================================================
    // getTeamTransfers
    // ================================================

    @Test
    @DisplayName("팀별 이적 조회 시 기본 페이지와 검색어를 전달한다")
    void getTeamTransfers_defaultParameters() throws Exception {

        // given
        Long teamId = 10L;

        AllTransfersDetails expected =
                createAllTransfersDetails(true, false);

        given(transferQueryOrchestrationService.getTeamTransfers(
                teamId, 0, ""
        )).willReturn(expected);

        // when & then
        mockMvc.perform(
                        get(BASE_URL + "/team/{teamId}", teamId)
                )
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(
                        MediaType.APPLICATION_JSON
                ))
                .andExpect(jsonPath("$.transfers").isArray())
                .andExpect(jsonPath("$.transfers.length()").value(1))

                .andExpect(jsonPath("$.transfers[0].transferId").value(100L))
                .andExpect(jsonPath("$.transfers[0].playerId").value(1L))
                .andExpect(jsonPath("$.transfers[0].playerName").value("Saka"))

                .andExpect(jsonPath("$.transfers[0].inTeamId").value(teamId))
                .andExpect(jsonPath("$.transfers[0].inTeamName").value("Chelsea"))
                .andExpect(jsonPath("$.transfers[0].outTeamId").value(20L))
                .andExpect(jsonPath("$.transfers[0].outTeamName").value("Arsenal"))

                .andExpect(jsonPath("$.transfers[0].date").value("2026-07-01"))
                .andExpect(jsonPath("$.transfers[0].type").value("Loan"))

                .andExpect(jsonPath("$.hasNext").value(true))
                .andExpect(jsonPath("$.hasPrevious").value(false));

        verify(transferQueryOrchestrationService).getTeamTransfers(
                teamId, 0, ""
        );
    }


    @Test
    @DisplayName("팀 ID와 페이지 번호 및 검색어를 전달한다")
    void getTeamTransfers_withFilters() throws Exception {

        // given
        Long teamId = 10L;

        AllTransfersDetails expected =
                createAllTransfersDetails(false, true);

        given(transferQueryOrchestrationService.getTeamTransfers(
                teamId, 2, "Saka"
        )).willReturn(expected);

        // when & then
        mockMvc.perform(
                        get(BASE_URL + "/team/{teamId}", teamId)
                                .param("page", "2")
                                .param("keyWord", "Saka")
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.transfers.length()").value(1))
                .andExpect(jsonPath("$.hasNext").value(false))
                .andExpect(jsonPath("$.hasPrevious").value(true));

        verify(transferQueryOrchestrationService).getTeamTransfers(
                teamId, 2, "Saka"
        );
    }


    @Test
    @DisplayName("팀에 이적 기록이 없으면 HTTP 200과 빈 배열을 반환한다")
    void getTeamTransfers_empty() throws Exception {

        // given
        Long teamId = 10L;

        AllTransfersDetails expected =
                createEmptyTransfersDetails();

        given(transferQueryOrchestrationService.getTeamTransfers(
                teamId, 0, ""
        )).willReturn(expected);

        // when & then
        mockMvc.perform(
                        get(BASE_URL + "/team/{teamId}", teamId)
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.transfers").isArray())
                .andExpect(jsonPath("$.transfers").isEmpty())
                .andExpect(jsonPath("$.hasNext").value(false))
                .andExpect(jsonPath("$.hasPrevious").value(false));

        verify(transferQueryOrchestrationService).getTeamTransfers(
                teamId, 0, ""
        );
    }


    @Test
    @DisplayName("존재하지 않는 팀의 이적 기록을 조회하면 HTTP 404를 반환한다")
    void getTeamTransfers_notFoundTeam() throws Exception {

        // given
        Long teamId = 999L;

        NotFoundTeamException exception =
                new NotFoundTeamException();

        given(transferQueryOrchestrationService.getTeamTransfers(
                teamId, 0, ""
        )).willThrow(exception);

        // when & then
        mockMvc.perform(
                        get(BASE_URL + "/team/{teamId}", teamId)
                )
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(
                        exception.getErrorCode().getCode()
                ))
                .andExpect(jsonPath("$.message").value(
                        exception.getErrorCode().getMessage()
                ));

        verify(transferQueryOrchestrationService).getTeamTransfers(
                teamId, 0, ""
        );
    }


    @Test
    @DisplayName("팀별 이적 조회에서도 검색어 정규화는 OrchestrationService에 위임한다")
    void getTeamTransfers_passRawKeyword() throws Exception {

        // given
        Long teamId = 10L;
        String keyWord = "  Saka  ";

        AllTransfersDetails expected =
                createEmptyTransfersDetails();

        given(transferQueryOrchestrationService.getTeamTransfers(
                teamId, 0, keyWord
        )).willReturn(expected);

        // when & then
        mockMvc.perform(
                        get(BASE_URL + "/team/{teamId}", teamId)
                                .param("keyWord", keyWord)
                )
                .andExpect(status().isOk());

        verify(transferQueryOrchestrationService).getTeamTransfers(
                teamId, 0, keyWord
        );
    }


    @ParameterizedTest
    @ValueSource(longs = {0L, -1L, -100L})
    @DisplayName("팀 ID가 0 이하이면 HTTP 400을 반환한다")
    void getTeamTransfers_invalidTeamId(Long teamId)
            throws Exception {

        // when & then
        mockMvc.perform(
                        get(BASE_URL + "/team/{teamId}", teamId)
                )
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code")
                        .value("INVALID_PARAMETER_VALUE"));

        verifyNoInteractions(transferQueryOrchestrationService);
    }


    @ParameterizedTest
    @ValueSource(strings = {
            "abc",
            "null",
            "1.5",
            "9223372036854775808"
    })
    @DisplayName("팀 ID 타입 변환에 실패하면 HTTP 400을 반환한다")
    void getTeamTransfers_invalidTeamIdType(String teamId)
            throws Exception {

        // when & then
        mockMvc.perform(
                        get(BASE_URL + "/team/{teamId}", teamId)
                )
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code")
                        .value("INVALID_PARAMETER_TYPE"));

        verifyNoInteractions(transferQueryOrchestrationService);
    }


    @ParameterizedTest
    @ValueSource(ints = {-1, -100})
    @DisplayName("팀별 이적 조회의 페이지 번호가 음수이면 HTTP 400을 반환한다")
    void getTeamTransfers_invalidPage(int page)
            throws Exception {

        // when & then
        mockMvc.perform(
                        get(BASE_URL + "/team/{teamId}", 10L)
                                .param("page", String.valueOf(page))
                )
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code")
                        .value("INVALID_PARAMETER_VALUE"));

        verifyNoInteractions(transferQueryOrchestrationService);
    }


    @ParameterizedTest
    @ValueSource(strings = {
            "abc",
            "1.5",
            "2147483648"
    })
    @DisplayName("팀별 이적 조회의 페이지 타입 변환에 실패하면 HTTP 400을 반환한다")
    void getTeamTransfers_invalidPageType(String page)
            throws Exception {

        // when & then
        mockMvc.perform(
                        get(BASE_URL + "/team/{teamId}", 10L)
                                .param("page", page)
                )
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code")
                        .value("INVALID_PARAMETER_TYPE"));

        verifyNoInteractions(transferQueryOrchestrationService);
    }


    // ================================================
    // Test Fixture
    // ================================================

    private PlayerTransferItem createPlayerTransferItem() {

        return new PlayerTransferItem(
                10L,
                "Chelsea",
                20L,
                "Arsenal",
                TRANSFER_DATE,
                "Loan"
        );
    }


    private TransferDetail createTransferDetail() {

        return new TransferDetail(
                100L,

                1L,
                "Saka",
                "https://media.api-sports.io/football/players/100.png",

                10L,
                "Chelsea",
                "https://media.api-sports.io/football/teams/49.png",

                20L,
                "Arsenal",
                "https://media.api-sports.io/football/teams/42.png",

                TRANSFER_DATE,
                "Loan"
        );
    }


    private AllTransfersDetails createAllTransfersDetails(
            boolean hasNext,
            boolean hasPrevious
    ) {

        return new AllTransfersDetails(
                List.of(createTransferDetail()),
                hasNext,
                hasPrevious
        );
    }


    private AllTransfersDetails createEmptyTransfersDetails() {

        return new AllTransfersDetails(
                List.of(),
                false,
                false
        );
    }
}