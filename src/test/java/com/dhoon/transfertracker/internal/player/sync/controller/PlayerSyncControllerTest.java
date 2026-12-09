package com.dhoon.transfertracker.internal.player.sync.controller;

import com.dhoon.transfertracker.internal.member.repository.MemberRepository;
import com.dhoon.transfertracker.internal.sync.player.controller.PlayerSyncController;
import com.dhoon.transfertracker.internal.sync.player.dto.record.PlayerSaveResponse;
import com.dhoon.transfertracker.internal.sync.player.service.impl.PlayerSyncOrchestrationService;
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

@WebMvcTest(PlayerSyncController.class)
@AutoConfigureMockMvc(addFilters = false)
class PlayerSyncControllerTest {

    private static final String REQUEST_URL =
            "/api/admin/sync/players/{playerApiId}";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private PlayerSyncOrchestrationService orchestrationService;

    @MockitoBean
    private MemberRepository memberRepository;


    @Test
    @DisplayName("유효한 선수 API ID로 동기화하면 HTTP 201과 선수 정보를 반환한다")
    void savePlayer_success() throws Exception {

        // given
        Long playerApiId = 1485L;

        PlayerSaveResponse response = new PlayerSaveResponse(
                1L,
                playerApiId,
                "Bruno Fernandes"
        );

        given(orchestrationService.syncPlayer(playerApiId))
                .willReturn(response);

        // when & then
        mockMvc.perform(post(REQUEST_URL, playerApiId))
                .andExpect(status().isCreated())
                .andExpect(content().contentTypeCompatibleWith(
                        MediaType.APPLICATION_JSON
                ))
                .andExpect(jsonPath("$.playerId").value(1L))
                .andExpect(jsonPath("$.playerApiId").value(1485L))
                .andExpect(jsonPath("$.playerName")
                        .value("Bruno Fernandes"));

        verify(orchestrationService)
                .syncPlayer(playerApiId);

        verifyNoMoreInteractions(orchestrationService);
    }


    @ParameterizedTest
    @ValueSource(longs = {1L, 100L, 2147483648L, Long.MAX_VALUE})
    @DisplayName("유효한 양수 Long 타입의 선수 API ID를 전달하면 정상 처리한다")
    void savePlayer_validPlayerApiId(Long playerApiId)
            throws Exception {

        // given
        PlayerSaveResponse response = new PlayerSaveResponse(
                1L,
                playerApiId,
                "testPlayer"
        );

        given(orchestrationService.syncPlayer(playerApiId))
                .willReturn(response);

        // when & then
        mockMvc.perform(post(REQUEST_URL, playerApiId))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.playerId").value(1L))
                .andExpect(jsonPath("$.playerApiId").value(playerApiId))
                .andExpect(jsonPath("$.playerName").value("testPlayer"));

        verify(orchestrationService)
                .syncPlayer(playerApiId);

        verifyNoMoreInteractions(orchestrationService);
    }


    @ParameterizedTest
    @ValueSource(longs = {0L, -1L, -100L, Long.MIN_VALUE})
    @DisplayName("선수 API ID가 0 또는 음수이면 HTTP 400을 반환한다")
    void savePlayer_invalidPlayerApiId(Long playerApiId)
            throws Exception {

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
    void savePlayer_invalidParameterType(String playerApiId)
            throws Exception {

        // when & then
        mockMvc.perform(post(REQUEST_URL, playerApiId))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code")
                        .value("INVALID_PARAMETER_TYPE"))
                .andExpect(jsonPath("$.message")
                        .value("잘못된 파라미터 타입입니다."));

        verifyNoInteractions(orchestrationService);
    }
}