package com.dhoon.transfertracker.internal.player.query.service.impl;

import com.dhoon.transfertracker.internal.player.domain.Player;
import com.dhoon.transfertracker.internal.player.exception.InvalidPlayerIdException;
import com.dhoon.transfertracker.internal.player.exception.NotFoundPlayerException;
import com.dhoon.transfertracker.internal.player.query.dto.record.PlayerItemResponse;
import com.dhoon.transfertracker.internal.player.query.dto.response.PlayerItemResponseDto;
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
import static org.mockito.BDDMockito.*;

@ExtendWith(MockitoExtension.class)
class PlayerQueryOrchestrationServiceTest {

    @Mock
    private PlayerQueryTxService txService;

    @InjectMocks
    private PlayerQueryOrchestrationService orchestrationService;


    @ParameterizedTest
    @ValueSource(longs = {1L, 100L})
    @DisplayName("유효한 선수 ID로 조회하면 TxService의 응답을 반환한다")
    void getPlayer_success(Long playerId) {

        // given
        Player player = mock(Player.class);

        given(player.getId()).willReturn(playerId);
        given(player.getDisplayName()).willReturn("Bruno Fernandes");
        given(player.getApiFootballId()).willReturn(111L);

        PlayerItemResponse expected = PlayerItemResponse.fromPlayer(player);

        given(txService.getPlayer(playerId))
                .willReturn(expected);

        // when
        PlayerItemResponse response = orchestrationService.getPlayer(playerId);

        // then
        assertThat(response).isSameAs(expected);
        verify(txService).getPlayer(playerId);
    }


    @ParameterizedTest
    @NullSource
    @ValueSource(longs = {0L, -1L, -100L})
    @DisplayName("유효하지 않은 선수 ID로 조회하면 예외가 발생한다")
    void getPlayer_invalidPlayerId(Long playerId) {

        // when & then
        assertThatThrownBy(() ->
                orchestrationService.getPlayer(playerId))
                .isExactlyInstanceOf(InvalidPlayerIdException.class);

        verifyNoInteractions(txService);
    }


    @Test
    @DisplayName("존재하지 않는 선수를 조회하면 TxService의 예외를 전파한다")
    void getPlayer_notFound() {

        // given
        Long playerId = 999L;

        NotFoundPlayerException exception = new NotFoundPlayerException();

        given(txService.getPlayer(playerId))
                .willThrow(exception);

        // when & then
        assertThatThrownBy(() -> orchestrationService.getPlayer(playerId))
                .isSameAs(exception);

        verify(txService, times(1)).getPlayer(playerId);
    }


}