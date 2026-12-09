package com.dhoon.transfertracker.internal.transfer.sync.controller;

import com.dhoon.transfertracker.external.football.exception.ApiFootballResponseException;
import com.dhoon.transfertracker.external.football.exception.InvalidApiFootballResponseException;
import com.dhoon.transfertracker.internal.member.repository.MemberRepository;
import com.dhoon.transfertracker.internal.sync.transfer.controller.TransferSyncController;
import com.dhoon.transfertracker.internal.sync.transfer.dto.record.PlayerTransferItem;
import com.dhoon.transfertracker.internal.sync.transfer.dto.record.PlayerTransfers;
import com.dhoon.transfertracker.internal.sync.transfer.service.impl.TransferSyncOrchestrationService;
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

@WebMvcTest(TransferSyncController.class)
@AutoConfigureMockMvc(addFilters = false)
class TransferSyncControllerTest {

    private static final String REQUEST_URL =
            "/api/admin/sync/transfers/{playerApiId}";

    private static final Long PLAYER_API_ID = 100L;

    private static final Long PLAYER_ID = 1L;

    private static final String PLAYER_NAME = "Saka";

    private static final String PLAYER_LOGO_URL =
            "https://media.api-sports.io/football/players/100.png";

    private static final String IN_TEAM_LOGO_URL =
            "https://media.api-sports.io/football/teams/49.png";

    private static final String OUT_TEAM_LOGO_URL =
            "https://media.api-sports.io/football/teams/42.png";

    private static final LocalDate TRANSFER_DATE =
            LocalDate.of(2026, 7, 1);

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private TransferSyncOrchestrationService orchestrationService;

    @MockitoBean
    private MemberRepository memberRepository;


    // ================================================
    // 정상 응답
    // ================================================

    @Test
    @DisplayName("선수 이적 동기화에 성공하면 HTTP 200과 이적 정보를 반환한다")
    void syncPlayerTransfers_success() throws Exception {

        // given
        PlayerTransfers response = createDefaultResponse();

        given(orchestrationService.syncPlayerTransfers(PLAYER_API_ID))
                .willReturn(response);

        // when & then
        mockMvc.perform(post(REQUEST_URL, PLAYER_API_ID))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(
                        MediaType.APPLICATION_JSON
                ))
                .andExpect(jsonPath("$.playerId").value(PLAYER_ID))
                .andExpect(jsonPath("$.playerName").value(PLAYER_NAME))
                .andExpect(jsonPath("$.playerLogoUrl").value(PLAYER_LOGO_URL))

                .andExpect(jsonPath("$.playerTransfers").isArray())
                .andExpect(jsonPath("$.playerTransfers.length()").value(1))

                .andExpect(jsonPath("$.playerTransfers[0].inTeamId")
                        .value(10L))
                .andExpect(jsonPath("$.playerTransfers[0].inTeamName")
                        .value("Chelsea"))
                .andExpect(jsonPath("$.playerTransfers[0].inTeamLogoUrl")
                        .value(IN_TEAM_LOGO_URL))

                .andExpect(jsonPath("$.playerTransfers[0].outTeamId")
                        .value(20L))
                .andExpect(jsonPath("$.playerTransfers[0].outTeamName")
                        .value("Arsenal"))
                .andExpect(jsonPath("$.playerTransfers[0].outTeamLogoUrl")
                        .value(OUT_TEAM_LOGO_URL))

                .andExpect(jsonPath("$.playerTransfers[0].transferType")
                        .value("Loan"))
                .andExpect(jsonPath("$.playerTransfers[0].transferDate")
                        .value("2026-07-01"));

        verify(orchestrationService)
                .syncPlayerTransfers(PLAYER_API_ID);

        verifyNoMoreInteractions(orchestrationService);
    }


    @Test
    @DisplayName("여러 이적 기록을 응답 리스트에 모두 포함한다")
    void syncPlayerTransfers_multipleTransfers() throws Exception {

        // given
        PlayerTransferItem firstTransfer =
                createDefaultTransferItem();

        PlayerTransferItem secondTransfer =
                new PlayerTransferItem(
                        20L,
                        "Arsenal",
                        OUT_TEAM_LOGO_URL,
                        30L,
                        "Liverpool",
                        "https://media.api-sports.io/football/teams/40.png",
                        "Free",
                        LocalDate.of(2024, 7, 1)
                );

        PlayerTransfers response =
                new PlayerTransfers(
                        PLAYER_ID,
                        PLAYER_NAME,
                        PLAYER_LOGO_URL,
                        List.of(firstTransfer, secondTransfer)
                );

        given(orchestrationService.syncPlayerTransfers(PLAYER_API_ID))
                .willReturn(response);

        // when & then
        mockMvc.perform(post(REQUEST_URL, PLAYER_API_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.playerTransfers.length()")
                        .value(2))

                .andExpect(jsonPath("$.playerTransfers[0].inTeamName")
                        .value("Chelsea"))
                .andExpect(jsonPath("$.playerTransfers[0].outTeamName")
                        .value("Arsenal"))
                .andExpect(jsonPath("$.playerTransfers[0].transferType")
                        .value("Loan"))
                .andExpect(jsonPath("$.playerTransfers[0].transferDate")
                        .value("2026-07-01"))

                .andExpect(jsonPath("$.playerTransfers[1].inTeamName")
                        .value("Arsenal"))
                .andExpect(jsonPath("$.playerTransfers[1].outTeamName")
                        .value("Liverpool"))
                .andExpect(jsonPath("$.playerTransfers[1].transferType")
                        .value("Free"))
                .andExpect(jsonPath("$.playerTransfers[1].transferDate")
                        .value("2024-07-01"));

        verify(orchestrationService)
                .syncPlayerTransfers(PLAYER_API_ID);

        verifyNoMoreInteractions(orchestrationService);
    }


    @Test
    @DisplayName("이적 기록이 없는 선수도 HTTP 200과 빈 리스트를 반환한다")
    void syncPlayerTransfers_emptyTransfers() throws Exception {

        // given
        PlayerTransfers response =
                new PlayerTransfers(
                        PLAYER_ID,
                        PLAYER_NAME,
                        PLAYER_LOGO_URL,
                        List.of()
                );

        given(orchestrationService.syncPlayerTransfers(PLAYER_API_ID))
                .willReturn(response);

        // when & then
        mockMvc.perform(post(REQUEST_URL, PLAYER_API_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.playerId").value(PLAYER_ID))
                .andExpect(jsonPath("$.playerName").value(PLAYER_NAME))
                .andExpect(jsonPath("$.playerLogoUrl").value(PLAYER_LOGO_URL))
                .andExpect(jsonPath("$.playerTransfers").isArray())
                .andExpect(jsonPath("$.playerTransfers").isEmpty());

        verify(orchestrationService)
                .syncPlayerTransfers(PLAYER_API_ID);

        verifyNoMoreInteractions(orchestrationService);
    }


    @Test
    @DisplayName("선수와 팀의 한글 이름을 응답에 정상적으로 포함한다")
    void syncPlayerTransfers_koreanNames() throws Exception {

        // given
        PlayerTransferItem transferItem =
                new PlayerTransferItem(
                        10L,
                        "첼시",
                        IN_TEAM_LOGO_URL,
                        20L,
                        "아스널",
                        OUT_TEAM_LOGO_URL,
                        "Loan",
                        TRANSFER_DATE
                );

        PlayerTransfers response =
                new PlayerTransfers(
                        PLAYER_ID,
                        "부카요 사카",
                        PLAYER_LOGO_URL,
                        List.of(transferItem)
                );

        given(orchestrationService.syncPlayerTransfers(PLAYER_API_ID))
                .willReturn(response);

        // when & then
        mockMvc.perform(post(REQUEST_URL, PLAYER_API_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.playerName")
                        .value("부카요 사카"))
                .andExpect(jsonPath("$.playerTransfers[0].inTeamName")
                        .value("첼시"))
                .andExpect(jsonPath("$.playerTransfers[0].outTeamName")
                        .value("아스널"));

        verify(orchestrationService)
                .syncPlayerTransfers(PLAYER_API_ID);

        verifyNoMoreInteractions(orchestrationService);
    }


    // ================================================
    // 요청 파라미터 검증
    // ================================================

    @ParameterizedTest
    @ValueSource(longs = {
            1L,
            100L,
            2147483648L,
            Long.MAX_VALUE
    })
    @DisplayName("유효한 양수 Long 타입의 선수 API ID를 전달한다")
    void syncPlayerTransfers_validPlayerApiId(
            Long playerApiId
    ) throws Exception {

        // given
        PlayerTransfers response =
                new PlayerTransfers(
                        PLAYER_ID,
                        PLAYER_NAME,
                        "https://media.api-sports.io/football/players/"
                                + playerApiId + ".png",
                        List.of()
                );

        given(orchestrationService.syncPlayerTransfers(playerApiId))
                .willReturn(response);

        // when & then
        mockMvc.perform(post(REQUEST_URL, playerApiId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.playerId").value(PLAYER_ID))
                .andExpect(jsonPath("$.playerName").value(PLAYER_NAME))
                .andExpect(jsonPath("$.playerTransfers").isEmpty());

        verify(orchestrationService)
                .syncPlayerTransfers(playerApiId);

        verifyNoMoreInteractions(orchestrationService);
    }


    @ParameterizedTest
    @ValueSource(longs = {
            0L,
            -1L,
            -100L,
            Long.MIN_VALUE
    })
    @DisplayName("선수 API ID가 0 또는 음수이면 HTTP 400을 반환한다")
    void syncPlayerTransfers_invalidPlayerApiId(
            Long playerApiId
    ) throws Exception {

        // when & then
        mockMvc.perform(post(REQUEST_URL, playerApiId))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code")
                        .value("INVALID_PARAMETER_VALUE"))
                .andExpect(jsonPath("$.message")
                        .value("잘못된 파라미터 값입니다."));

        verifyNoInteractions(orchestrationService);
    }


    @ParameterizedTest
    @ValueSource(strings = {
            "abc",
            "null",
            "1.5",
            "9223372036854775808"
    })
    @DisplayName("선수 API ID의 타입 변환에 실패하면 HTTP 400을 반환한다")
    void syncPlayerTransfers_invalidParameterType(
            String playerApiId
    ) throws Exception {

        // when & then
        mockMvc.perform(post(REQUEST_URL, playerApiId))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code")
                        .value("INVALID_PARAMETER_TYPE"))
                .andExpect(jsonPath("$.message")
                        .value("잘못된 파라미터 타입입니다."));

        verifyNoInteractions(orchestrationService);
    }


    // ================================================
    // 외부 API 예외 처리
    // ================================================

    @Test
    @DisplayName("외부 API 오류가 발생하면 정의된 에러 응답을 반환한다")
    void syncPlayerTransfers_apiFootballResponseException()
            throws Exception {

        // given
        ApiFootballResponseException exception =
                new ApiFootballResponseException();

        given(orchestrationService.syncPlayerTransfers(PLAYER_API_ID))
                .willThrow(exception);

        var errorCode = exception.getErrorCode();

        // when & then
        mockMvc.perform(post(REQUEST_URL, PLAYER_API_ID))
                .andExpect(status().is(errorCode.getStatus().value()))
                .andExpect(jsonPath("$.code")
                        .value(errorCode.getCode()))
                .andExpect(jsonPath("$.message")
                        .value(errorCode.getMessage()));

        verify(orchestrationService)
                .syncPlayerTransfers(PLAYER_API_ID);

        verifyNoMoreInteractions(orchestrationService);
    }


    @Test
    @DisplayName("외부 API 응답 검증 실패 시 정의된 에러 응답을 반환한다")
    void syncPlayerTransfers_invalidApiFootballResponseException()
            throws Exception {

        // given
        InvalidApiFootballResponseException exception =
                new InvalidApiFootballResponseException();

        given(orchestrationService.syncPlayerTransfers(PLAYER_API_ID))
                .willThrow(exception);

        var errorCode = exception.getErrorCode();

        // when & then
        mockMvc.perform(post(REQUEST_URL, PLAYER_API_ID))
                .andExpect(status().is(errorCode.getStatus().value()))
                .andExpect(jsonPath("$.code")
                        .value(errorCode.getCode()))
                .andExpect(jsonPath("$.message")
                        .value(errorCode.getMessage()));

        verify(orchestrationService)
                .syncPlayerTransfers(PLAYER_API_ID);

        verifyNoMoreInteractions(orchestrationService);
    }


    // ================================================
    // HTTP Method 검증
    // ================================================

    @Test
    @DisplayName("GET 요청으로 동기화 API를 호출하면 HTTP 405를 반환한다")
    void syncPlayerTransfers_invalidHttpMethod() throws Exception {

        // when & then
        mockMvc.perform(get(REQUEST_URL, PLAYER_API_ID))
                .andExpect(status().isMethodNotAllowed());

        verifyNoInteractions(orchestrationService);
    }


    // ================================================
    // Test Fixture
    // ================================================

    private PlayerTransfers createDefaultResponse() {

        return new PlayerTransfers(
                PLAYER_ID,
                PLAYER_NAME,
                PLAYER_LOGO_URL,
                List.of(createDefaultTransferItem())
        );
    }


    private PlayerTransferItem createDefaultTransferItem() {

        return new PlayerTransferItem(
                10L,
                "Chelsea",
                IN_TEAM_LOGO_URL,
                20L,
                "Arsenal",
                OUT_TEAM_LOGO_URL,
                "Loan",
                TRANSFER_DATE
        );
    }
}