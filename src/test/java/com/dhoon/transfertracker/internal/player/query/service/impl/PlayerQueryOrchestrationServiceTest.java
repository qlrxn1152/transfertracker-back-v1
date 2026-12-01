package com.dhoon.transfertracker.internal.player.query.service.impl;

import com.dhoon.transfertracker.internal.player.domain.Player;
import com.dhoon.transfertracker.internal.player.exception.InvalidPlayerIdException;
import com.dhoon.transfertracker.internal.player.exception.InvalidPlayerSearchPageValueException;
import com.dhoon.transfertracker.internal.player.exception.NotFoundPlayerException;
import com.dhoon.transfertracker.internal.player.query.dto.record.PlayerItemResponse;
import com.dhoon.transfertracker.internal.player.query.dto.record.PlayersResponse;
import com.dhoon.transfertracker.internal.player.query.dto.response.PlayerItemResponseDto;
import com.dhoon.transfertracker.internal.team.domain.LeagueCode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.SliceImpl;
import org.springframework.data.domain.Sort;

import java.util.List;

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


    @ParameterizedTest
    @ValueSource(ints = {0, 2, 100})
    @DisplayName(value = "선수들 목록을 조회할 수 있다.")
    void getPlayers(int page) throws Exception {
        // given

        String keyWord = "Bruno";
        LeagueCode leagueCode = LeagueCode.EPL;
        Long teamId = 1L;

        PageRequest pageable = createPageRequest(page);

        SliceImpl<PlayerItemResponse> slice = new SliceImpl<>(List.of(PlayerItemResponse.fromPlayer(Player.createPlayer("Bruno", 111L))), pageable, false);

        PlayersResponse expected = PlayersResponse.create(slice);

        given(txService.getPlayers(pageable, keyWord, leagueCode, teamId))
                .willReturn(expected);


        // when
        PlayersResponse response = orchestrationService.getPlayers(page, keyWord, leagueCode, teamId);


        // then
        assertThat(response).isSameAs(expected);

        verify(txService).getPlayers(pageable, keyWord, leagueCode, teamId);

        verifyNoMoreInteractions(txService);
    }

    @Test
    @DisplayName("검색어의 앞뒤 공백을 제거하고 내부 공백은 유지한다")
    void getPlayers_normalizeKeyWord() {

        // given
        PageRequest pageable = createPageRequest(0);

        PlayersResponse expected =
                new PlayersResponse(List.of(), false, false);

        given(txService.getPlayers(
                pageable, "Bruno Fernandes", null, null
        )).willReturn(expected);

        // when
        PlayersResponse response =
                orchestrationService.getPlayers(
                        0, "  Bruno Fernandes  ", null, null
                );

        // then
        assertThat(response).isSameAs(expected);

        verify(txService).getPlayers(
                pageable, "Bruno Fernandes", null, null
        );
    }


    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", " ", "   ", "\t\n"})
    @DisplayName("검색어가 null 또는 공백이면 빈 문자열로 변환한다")
    void getPlayers_emptyKeyWord(String keyWord) {

        // given
        PageRequest pageable = createPageRequest(0);

        PlayersResponse expected =
                new PlayersResponse(List.of(), false, false);

        given(txService.getPlayers(
                pageable, "", null, null
        )).willReturn(expected);

        // when
        PlayersResponse response =
                orchestrationService.getPlayers(
                        0, keyWord, null, null
                );

        // then
        assertThat(response).isSameAs(expected);

        verify(txService).getPlayers(
                pageable, "", null, null
        );
    }


    @ParameterizedTest
    @ValueSource(ints = {-1, -100, Integer.MIN_VALUE})
    @DisplayName("페이지 번호가 음수이면 예외가 발생한다")
    void getPlayers_invalidPage(int page) {

        // when & then
        assertThatThrownBy(() ->
                orchestrationService.getPlayers(
                        page, "", null, null
                ))
                .isExactlyInstanceOf(
                        InvalidPlayerSearchPageValueException.class
                );

        verifyNoInteractions(txService);
    }


    @Test
    @DisplayName("선수 목록 조회 중 TxService에서 발생한 예외를 전파한다")
    void getPlayers_propagateException() {

        // given
        PageRequest pageable = createPageRequest(0);

        RuntimeException exception =
                new RuntimeException("조회 실패");

        given(txService.getPlayers(
                pageable, "", null, null
        )).willThrow(exception);

        // when & then
        assertThatThrownBy(() ->
                orchestrationService.getPlayers(
                        0, "", null, null
                ))
                .isSameAs(exception);

        verify(txService).getPlayers(
                pageable, "", null, null
        );
    }




    private PageRequest createPageRequest(int page) {

        return PageRequest.of(
                page,
                50,
                Sort.by(
                        Sort.Order.asc("playerName"),
                        Sort.Order.asc("id")
                )
        );
    }

}