package com.dhoon.transfertracker.internal.transfer.query.service.impl;

import com.dhoon.transfertracker.internal.player.exception.InvalidPlayerIdException;
import com.dhoon.transfertracker.internal.player.exception.NotFoundPlayerException;
import com.dhoon.transfertracker.internal.team.exception.NotFoundTeamException;
import com.dhoon.transfertracker.internal.transfer.query.dto.record.PlayerTransferItem;
import com.dhoon.transfertracker.internal.transfer.query.dto.record.PlayerTransfers;
import com.dhoon.transfertracker.internal.transfer.query.service.TransferService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.BDDMockito.*;
import static org.mockito.Mockito.*;
import com.dhoon.transfertracker.internal.transfer.exception.InvalidTransferIdException;
import com.dhoon.transfertracker.internal.transfer.exception.NotFoundTransferException;
import com.dhoon.transfertracker.internal.transfer.query.dto.record.TransferDetail;
import com.dhoon.transfertracker.internal.team.domain.LeagueCode;
import com.dhoon.transfertracker.internal.team.exception.InvalidTeamIdException;
import com.dhoon.transfertracker.internal.transfer.exception.InvalidTransferSearchPageValueException;
import com.dhoon.transfertracker.internal.transfer.query.dto.record.AllTransfersDetails;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.springframework.data.domain.PageRequest;

@ExtendWith(MockitoExtension.class)
class TransferQueryOrchestrationServiceTest {

    @Mock
    private TransferService txService;

    @InjectMocks
    private TransferQueryOrchestrationService orchestrationService;


    // ================================================
    // getPlayerTransfers
    // ================================================

    @Test
    @DisplayName("유효한 선수 ID를 전달하면 선수의 이적 정보를 반환한다")
    void getPlayerTransfers_success() {

        // given
        Long playerId = 1L;

        PlayerTransferItem item = new PlayerTransferItem(
                10L,
                "Chelsea",
                20L,
                "Arsenal",
                LocalDate.of(2026, 7, 1),
                "Loan"
        );

        PlayerTransfers expected = new PlayerTransfers(
                "Saka",
                List.of(item)
        );

        given(txService.getPlayerTransfers(playerId))
                .willReturn(expected);

        // when
        PlayerTransfers response = orchestrationService.getPlayerTransfers(playerId);

        // then
        assertThat(response).isSameAs(expected);

        verify(txService).getPlayerTransfers(playerId);
        verifyNoMoreInteractions(txService);
    }


    @ParameterizedTest
    @NullSource
    @ValueSource(longs = {0L, -1L, -100L, Long.MIN_VALUE})
    @DisplayName("선수 ID가 null 또는 0 이하이면 예외가 발생한다")
    void getPlayerTransfers_invalidPlayerId(Long playerId) {

        // when & then
        assertThatThrownBy(() -> orchestrationService.getPlayerTransfers(playerId))
                .isInstanceOf(InvalidPlayerIdException.class);

        verifyNoInteractions(txService);
    }


    @Test
    @DisplayName("존재하지 않는 선수 조회 시 TxService의 예외를 그대로 전달한다")
    void getPlayerTransfers_notFoundPlayer() {

        // given
        Long playerId = 999L;

        NotFoundPlayerException exception = new NotFoundPlayerException();

        given(txService.getPlayerTransfers(playerId))
                .willThrow(exception);

        // when & then
        assertThatThrownBy(() -> orchestrationService.getPlayerTransfers(playerId))
                .isSameAs(exception);

        verify(txService).getPlayerTransfers(playerId);
    }


    @Test
    @DisplayName("이적 이력이 없는 선수의 응답도 그대로 반환한다")
    void getPlayerTransfers_emptyTransfers() {

        // given
        Long playerId = 1L;

        PlayerTransfers expected = new PlayerTransfers(
                "Saka",
                List.of()
        );

        given(txService.getPlayerTransfers(playerId))
                .willReturn(expected);

        // when
        PlayerTransfers response = orchestrationService.getPlayerTransfers(playerId);

        // then
        assertThat(response).isSameAs(expected);

        assertThat(response.transfers()).isEmpty();

        verify(txService).getPlayerTransfers(playerId);
    }

    // ================================================
// getTransfer
// ================================================

    @Test
    @DisplayName("유효한 이적 ID를 전달하면 이적 상세 정보를 반환한다")
    void getTransfer_success() {

        // given
        Long transferId = 100L;

        TransferDetail expected = new TransferDetail(
                transferId,

                1L,
                "Saka",
                "https://media.api-sports.io/football/players/100.png",

                10L,
                "Chelsea",
                "https://media.api-sports.io/football/teams/49.png",

                20L,
                "Arsenal",
                "https://media.api-sports.io/football/teams/42.png",

                LocalDate.of(2026, 7, 1),
                "Loan"
        );

        given(txService.getTransfer(transferId))
                .willReturn(expected);

        // when
        TransferDetail response = orchestrationService.getTransfer(transferId);

        // then
        assertThat(response).isSameAs(expected);

        verify(txService).getTransfer(transferId);

        verifyNoMoreInteractions(txService);
    }


    @ParameterizedTest
    @NullSource
    @ValueSource(longs = {0L, -1L, -100L, Long.MIN_VALUE})
    @DisplayName("이적 ID가 null 또는 0 이하이면 예외가 발생한다")
    void getTransfer_invalidTransferId(Long transferId) {

        // when & then
        assertThatThrownBy(() -> orchestrationService.getTransfer(transferId))
                .isInstanceOf(InvalidTransferIdException.class);

        verifyNoInteractions(txService);
    }


    @Test
    @DisplayName("존재하지 않는 이적 조회 시 TxService의 예외를 그대로 전달한다")
    void getTransfer_notFoundTransfer() {

        // given
        Long transferId = 999L;

        NotFoundTransferException exception = new NotFoundTransferException();

        given(txService.getTransfer(transferId))
                .willThrow(exception);

        // when & then
        assertThatThrownBy(() -> orchestrationService.getTransfer(transferId))
                .isSameAs(exception);

        verify(txService).getTransfer(transferId);
    }

    // ================================================
// getTransfers
// ================================================

    @Test
    @DisplayName("유효한 조회 요청을 전달하면 전체 이적 정보를 반환한다")
    void getTransfers_success() {

        // given
        int page = 0;

        PageRequest pageable = PageRequest.of(page, 50);

        AllTransfersDetails expected =
                new AllTransfersDetails(List.of(), false, false);

        given(txService.getTransfers(
                pageable, "", null, null
        )).willReturn(expected);

        // when
        AllTransfersDetails response =
                orchestrationService.getTransfers(
                        page, null, null, null
                );

        // then
        assertThat(response).isSameAs(expected);

        verify(txService).getTransfers(
                pageable, "", null, null
        );

        verifyNoMoreInteractions(txService);
    }


    @ParameterizedTest
    @ValueSource(ints = {-1, -10, Integer.MIN_VALUE})
    @DisplayName("페이지 번호가 음수이면 예외가 발생한다")
    void getTransfers_invalidPage(int page) {

        // when & then
        assertThatThrownBy(() ->
                orchestrationService.getTransfers(
                        page, null, null, null
                )
        ).isInstanceOf(
                InvalidTransferSearchPageValueException.class
        );

        verifyNoInteractions(txService);
    }


    @ParameterizedTest
    @ValueSource(longs = {0L, -1L, -100L, Long.MIN_VALUE})
    @DisplayName("선택적 팀 ID가 0 이하이면 예외가 발생한다")
    void getTransfers_invalidOptionalTeamId(Long teamId) {

        // when & then
        assertThatThrownBy(() ->
                orchestrationService.getTransfers(
                        0, null, null, teamId
                )
        ).isInstanceOf(InvalidTeamIdException.class);

        verifyNoInteractions(txService);
    }


    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {
            " ",
            "   ",
            "\t",
            "\n",
            "\u3000"
    })
    @DisplayName("검색어가 null 또는 공백이면 빈 문자열로 정규화한다")
    void getTransfers_emptyKeyword(String keyWord) {

        // given
        PageRequest pageable = PageRequest.of(0, 50);

        AllTransfersDetails expected =
                new AllTransfersDetails(List.of(), false, false);

        given(txService.getTransfers(
                pageable, "", null, null
        )).willReturn(expected);

        // when
        AllTransfersDetails response =
                orchestrationService.getTransfers(
                        0, keyWord, null, null
                );

        // then
        assertThat(response).isSameAs(expected);

        verify(txService).getTransfers(
                pageable, "", null, null
        );
    }


    @ParameterizedTest
    @ValueSource(strings = {
            " Messi",
            "Messi ",
            "  Messi  ",
            "\tMessi\n",
            "\u3000Messi\u3000"
    })
    @DisplayName("검색어 앞뒤의 공백을 제거하여 전달한다")
    void getTransfers_normalizeKeyword(String keyWord) {

        // given
        PageRequest pageable = PageRequest.of(0, 50);

        AllTransfersDetails expected =
                new AllTransfersDetails(List.of(), false, false);

        given(txService.getTransfers(
                pageable, "Messi", null, null
        )).willReturn(expected);

        // when
        AllTransfersDetails response =
                orchestrationService.getTransfers(
                        0, keyWord, null, null
                );

        // then
        assertThat(response).isSameAs(expected);

        verify(txService).getTransfers(
                pageable, "Messi", null, null
        );
    }


    @Test
    @DisplayName("검색어 내부의 공백은 유지한다")
    void getTransfers_preserveInternalWhitespace() {

        // given
        PageRequest pageable = PageRequest.of(0, 50);

        AllTransfersDetails expected =
                new AllTransfersDetails(List.of(), false, false);

        given(txService.getTransfers(
                pageable, "Lionel Messi", null, null
        )).willReturn(expected);

        // when
        AllTransfersDetails response =
                orchestrationService.getTransfers(
                        0, "  Lionel Messi  ", null, null
                );

        // then
        assertThat(response).isSameAs(expected);

        verify(txService).getTransfers(
                pageable, "Lionel Messi", null, null
        );
    }


    @ParameterizedTest
    @ValueSource(ints = {0, 1, 5, 100})
    @DisplayName("요청한 페이지 번호와 고정된 페이지 크기를 전달한다")
    void getTransfers_pageRequest(int page) {

        // given
        PageRequest pageable = PageRequest.of(page, 50);

        AllTransfersDetails expected =
                new AllTransfersDetails(
                        List.of(), false, page > 0
                );

        given(txService.getTransfers(
                pageable, "", null, null
        )).willReturn(expected);

        // when
        AllTransfersDetails response =
                orchestrationService.getTransfers(
                        page, null, null, null
                );

        // then
        assertThat(response).isSameAs(expected);

        verify(txService).getTransfers(
                pageable, "", null, null
        );
    }


    @Test
    @DisplayName("리그 코드만 전달하면 리그 검색 조건을 적용한다")
    void getTransfers_leagueFilter() {

        // given
        PageRequest pageable = PageRequest.of(0, 50);

        LeagueCode leagueCode = LeagueCode.EPL;

        AllTransfersDetails expected =
                new AllTransfersDetails(List.of(), false, false);

        given(txService.getTransfers(
                pageable, "", leagueCode, null
        )).willReturn(expected);

        // when
        AllTransfersDetails response =
                orchestrationService.getTransfers(
                        0, null, leagueCode, null
                );

        // then
        assertThat(response).isSameAs(expected);

        verify(txService).getTransfers(
                pageable, "", leagueCode, null
        );
    }


    @Test
    @DisplayName("팀 ID만 전달하면 팀 검색 조건을 적용한다")
    void getTransfers_teamFilter() {

        // given
        PageRequest pageable = PageRequest.of(0, 50);

        Long teamId = 10L;

        AllTransfersDetails expected =
                new AllTransfersDetails(List.of(), false, false);

        given(txService.getTransfers(
                pageable, "", null, teamId
        )).willReturn(expected);

        // when
        AllTransfersDetails response =
                orchestrationService.getTransfers(
                        0, null, null, teamId
                );

        // then
        assertThat(response).isSameAs(expected);

        verify(txService).getTransfers(
                pageable, "", null, teamId
        );
    }


    @Test
    @DisplayName("페이지 번호, 정규화된 검색어, 리그 코드와 팀 ID를 모두 전달한다")
    void getTransfers_combinedFilters() {

        // given
        int page = 2;

        PageRequest pageable = PageRequest.of(page, 50);

        LeagueCode leagueCode = LeagueCode.EPL;
        Long teamId = 10L;

        AllTransfersDetails expected =
                new AllTransfersDetails(List.of(), false, true);

        given(txService.getTransfers(
                pageable, "Saka", leagueCode, teamId
        )).willReturn(expected);

        // when
        AllTransfersDetails response =
                orchestrationService.getTransfers(
                        page, "  Saka  ", leagueCode, teamId
                );

        // then
        assertThat(response).isSameAs(expected);

        verify(txService).getTransfers(
                pageable, "Saka", leagueCode, teamId
        );

        verifyNoMoreInteractions(txService);
    }

    // ================================================
// getTeamTransfers
// ================================================

    @Test
    @DisplayName("유효한 팀 ID로 해당 팀의 이적 정보를 반환한다")
    void getTeamTransfers_success() {

        // given
        Long teamId = 10L;
        PageRequest pageable = PageRequest.of(0, 50);

        TransferDetail detail = new TransferDetail(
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

                LocalDate.of(2026, 7, 1),
                "Loan"
        );

        AllTransfersDetails expected =
                new AllTransfersDetails(
                        List.of(detail), false, false
                );

        given(txService.getTeamTransfers(
                teamId, pageable, ""
        )).willReturn(expected);

        // when
        AllTransfersDetails response =
                orchestrationService.getTeamTransfers(
                        teamId, 0, null
                );

        // then
        assertThat(response).isSameAs(expected);

        verify(txService).getTeamTransfers(
                teamId, pageable, ""
        );

        verifyNoMoreInteractions(txService);
    }


    @ParameterizedTest
    @NullSource
    @ValueSource(longs = {0L, -1L, -100L, Long.MIN_VALUE})
    @DisplayName("팀 ID가 null 또는 0 이하이면 예외가 발생한다")
    void getTeamTransfers_invalidTeamId(Long teamId) {

        // when & then
        assertThatThrownBy(() ->
                orchestrationService.getTeamTransfers(
                        teamId, 0, null
                )
        ).isInstanceOf(InvalidTeamIdException.class);

        verifyNoInteractions(txService);
    }


    @ParameterizedTest
    @ValueSource(ints = {-1, -10, Integer.MIN_VALUE})
    @DisplayName("페이지 번호가 음수이면 예외가 발생한다")
    void getTeamTransfers_invalidPage(int page) {

        // when & then
        assertThatThrownBy(() ->
                orchestrationService.getTeamTransfers(
                        10L, page, null
                )
        ).isInstanceOf(
                InvalidTransferSearchPageValueException.class
        );

        verifyNoInteractions(txService);
    }


    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {
            " ",
            "   ",
            "\t",
            "\n",
            "\u3000"
    })
    @DisplayName("검색어가 null 또는 공백이면 빈 문자열로 정규화한다")
    void getTeamTransfers_emptyKeyword(String keyWord) {

        // given
        Long teamId = 10L;
        PageRequest pageable = PageRequest.of(0, 50);

        AllTransfersDetails expected =
                new AllTransfersDetails(
                        List.of(), false, false
                );

        given(txService.getTeamTransfers(
                teamId, pageable, ""
        )).willReturn(expected);

        // when
        AllTransfersDetails response =
                orchestrationService.getTeamTransfers(
                        teamId, 0, keyWord
                );

        // then
        assertThat(response).isSameAs(expected);

        verify(txService).getTeamTransfers(
                teamId, pageable, ""
        );
    }


    @ParameterizedTest
    @ValueSource(strings = {
            " Messi",
            "Messi ",
            "  Messi  ",
            "\tMessi\n",
            "\u3000Messi\u3000"
    })
    @DisplayName("검색어 앞뒤의 공백을 제거하여 전달한다")
    void getTeamTransfers_normalizeKeyword(String keyWord) {

        // given
        Long teamId = 10L;
        PageRequest pageable = PageRequest.of(0, 50);

        AllTransfersDetails expected =
                new AllTransfersDetails(
                        List.of(), false, false
                );

        given(txService.getTeamTransfers(
                teamId, pageable, "Messi"
        )).willReturn(expected);

        // when
        AllTransfersDetails response =
                orchestrationService.getTeamTransfers(
                        teamId, 0, keyWord
                );

        // then
        assertThat(response).isSameAs(expected);

        verify(txService).getTeamTransfers(
                teamId, pageable, "Messi"
        );
    }


    @Test
    @DisplayName("검색어 내부의 공백은 유지한다")
    void getTeamTransfers_preserveInternalWhitespace() {

        // given
        Long teamId = 10L;
        PageRequest pageable = PageRequest.of(0, 50);

        AllTransfersDetails expected =
                new AllTransfersDetails(
                        List.of(), false, false
                );

        given(txService.getTeamTransfers(
                teamId, pageable, "Lionel Messi"
        )).willReturn(expected);

        // when
        AllTransfersDetails response =
                orchestrationService.getTeamTransfers(
                        teamId, 0, "  Lionel Messi  "
                );

        // then
        assertThat(response).isSameAs(expected);

        verify(txService).getTeamTransfers(
                teamId, pageable, "Lionel Messi"
        );
    }


    @ParameterizedTest
    @ValueSource(ints = {0, 1, 5, 100})
    @DisplayName("요청한 페이지 번호와 고정된 페이지 크기를 전달한다")
    void getTeamTransfers_pageRequest(int page) {

        // given
        Long teamId = 10L;
        PageRequest pageable = PageRequest.of(page, 50);

        AllTransfersDetails expected =
                new AllTransfersDetails(
                        List.of(), false, page > 0
                );

        given(txService.getTeamTransfers(
                teamId, pageable, ""
        )).willReturn(expected);

        // when
        AllTransfersDetails response =
                orchestrationService.getTeamTransfers(
                        teamId, page, null
                );

        // then
        assertThat(response).isSameAs(expected);

        verify(txService).getTeamTransfers(
                teamId, pageable, ""
        );
    }


    @Test
    @DisplayName("팀이 존재하지 않으면 TxService의 예외를 그대로 전달한다")
    void getTeamTransfers_notFoundTeam() {

        // given
        Long teamId = 999L;
        PageRequest pageable = PageRequest.of(0, 50);

        NotFoundTeamException exception =
                new NotFoundTeamException();

        given(txService.getTeamTransfers(
                teamId, pageable, ""
        )).willThrow(exception);

        // when & then
        assertThatThrownBy(() ->
                orchestrationService.getTeamTransfers(
                        teamId, 0, null
                )
        ).isSameAs(exception);

        verify(txService).getTeamTransfers(
                teamId, pageable, ""
        );
    }


    @Test
    @DisplayName("팀의 이적 기록이 없으면 빈 목록 응답을 그대로 반환한다")
    void getTeamTransfers_emptyTransfers() {

        // given
        Long teamId = 10L;
        PageRequest pageable = PageRequest.of(0, 50);

        AllTransfersDetails expected =
                new AllTransfersDetails(
                        List.of(), false, false
                );

        given(txService.getTeamTransfers(
                teamId, pageable, ""
        )).willReturn(expected);

        // when
        AllTransfersDetails response =
                orchestrationService.getTeamTransfers(
                        teamId, 0, null
                );

        // then
        assertThat(response).isSameAs(expected);
        assertThat(response.transfers()).isEmpty();

        verify(txService).getTeamTransfers(
                teamId, pageable, ""
        );
    }


    @Test
    @DisplayName("팀 ID와 페이지 번호 및 정규화된 검색어를 함께 전달한다")
    void getTeamTransfers_combinedArguments() {

        // given
        Long teamId = 10L;
        int page = 2;

        PageRequest pageable = PageRequest.of(page, 50);

        AllTransfersDetails expected =
                new AllTransfersDetails(
                        List.of(), false, true
                );

        given(txService.getTeamTransfers(
                teamId, pageable, "Saka"
        )).willReturn(expected);

        // when
        AllTransfersDetails response =
                orchestrationService.getTeamTransfers(
                        teamId, page, "  Saka  "
                );

        // then
        assertThat(response).isSameAs(expected);

        verify(txService).getTeamTransfers(
                teamId, pageable, "Saka"
        );

        verifyNoMoreInteractions(txService);
    }
}