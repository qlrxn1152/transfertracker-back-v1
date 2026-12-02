package com.dhoon.transfertracker.internal.transfer.query.service.impl;

import com.dhoon.transfertracker.internal.player.domain.Player;
import com.dhoon.transfertracker.internal.player.exception.NotFoundPlayerException;
import com.dhoon.transfertracker.internal.player.repository.PlayerRepository;
import com.dhoon.transfertracker.internal.team.domain.Team;
import com.dhoon.transfertracker.internal.team.exception.NotFoundTeamException;
import com.dhoon.transfertracker.internal.team.repository.TeamRepository;
import com.dhoon.transfertracker.internal.transfer.domain.Transfer;
import com.dhoon.transfertracker.internal.transfer.exception.NotFoundTransferException;
import com.dhoon.transfertracker.internal.transfer.query.dto.record.PlayerTransferItem;
import com.dhoon.transfertracker.internal.transfer.query.dto.record.PlayerTransfers;
import com.dhoon.transfertracker.internal.transfer.query.dto.record.TransferDetail;
import com.dhoon.transfertracker.internal.transfer.query.repository.TransferQueryRepository;
import com.dhoon.transfertracker.internal.transfer.repository.TransferRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;
import com.dhoon.transfertracker.internal.team.domain.LeagueCode;
import com.dhoon.transfertracker.internal.transfer.query.dto.record.AllTransfersDetails;
import com.dhoon.transfertracker.internal.transfer.query.dto.record.TransferDetail;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
import org.springframework.data.domain.SliceImpl;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.BDDMockito.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TransferQueryTxServiceTest {

    @Mock
    private TransferRepository transferRepository;

    @Mock
    private PlayerRepository playerRepository;

    @Mock
    private TeamRepository teamRepository;

    @Mock
    private TransferQueryRepository transferQueryRepository;

    @InjectMocks
    private TransferQueryTxService txService;

    private Player player;
    private Team inTeam;
    private Team outTeam;

    private static final Long PLAYER_ID = 1L;

    private static final LocalDate TRANSFER_DATE = LocalDate.of(2026, 7, 1);

    @BeforeEach
    void setUp() {
        player = createPlayer(PLAYER_ID, 100L, "Saka");
        inTeam = createTeam(10L, 49L, "Chelsea");
        outTeam = createTeam(20L, 42L, "Arsenal");
    }


    // ================================================
    // getPlayerTransfers
    // ================================================

    @Test
    @DisplayName("선수 이름과 해당 선수의 이적 이력을 반환한다")
    void getPlayerTransfers_success() {

        // given
        Transfer transfer = Transfer.createTransfer(
                player,
                inTeam,
                outTeam,
                "Loan",
                TRANSFER_DATE
        );

        given(playerRepository.findById(PLAYER_ID))
                .willReturn(Optional.of(player));

        given(transferRepository.findPlayerTransfersWithDetail(PLAYER_ID))
                .willReturn(List.of(transfer));

        // when
        PlayerTransfers response = txService.getPlayerTransfers(PLAYER_ID);

        // then
        assertThat(response.playerName()).isEqualTo("Saka");

        assertThat(response.transfers()).hasSize(1);

        PlayerTransferItem item = response.transfers().getFirst();

        assertThat(item.inTeamId()).isEqualTo(10L);
        assertThat(item.inTeamName()).isEqualTo("Chelsea");

        assertThat(item.outTeamId()).isEqualTo(20L);
        assertThat(item.outTeamName()).isEqualTo("Arsenal");

        assertThat(item.date()).isEqualTo(TRANSFER_DATE);
        assertThat(item.type()).isEqualTo("Loan");

        verify(playerRepository).findById(PLAYER_ID);
        verify(transferRepository).findPlayerTransfersWithDetail(PLAYER_ID);
    }


    @Test
    @DisplayName("존재하지 않는 선수의 이적 이력을 조회하면 예외가 발생한다")
    void getPlayerTransfers_notFoundPlayer() {

        // given
        given(playerRepository.findById(PLAYER_ID))
                .willReturn(Optional.empty());

        // when & then
        assertThatThrownBy(() -> txService.getPlayerTransfers(PLAYER_ID)
        ).isInstanceOf(NotFoundPlayerException.class);

        verify(playerRepository).findById(PLAYER_ID);
        verifyNoInteractions(transferRepository);
    }


    @Test
    @DisplayName("이적 이력이 없는 선수는 선수 이름과 빈 리스트를 반환한다")
    void getPlayerTransfers_emptyTransfers() {

        // given
        given(playerRepository.findById(PLAYER_ID))
                .willReturn(Optional.of(player));

        given(transferRepository.findPlayerTransfersWithDetail(PLAYER_ID))
                .willReturn(List.of());

        // when
        PlayerTransfers response = txService.getPlayerTransfers(PLAYER_ID);

        // then
        assertThat(response.playerName()).isEqualTo("Saka");
        assertThat(response.transfers()).isEmpty();

        verify(playerRepository).findById(PLAYER_ID);
        verify(transferRepository).findPlayerTransfersWithDetail(PLAYER_ID);
    }


    @Test
    @DisplayName("선수의 한글 이름이 존재하면 한글 이름을 반환한다")
    void getPlayerTransfers_koreanPlayerName() {

        // given
        player.assignKoPlayerName("부카요 사카");

        given(playerRepository.findById(PLAYER_ID))
                .willReturn(Optional.of(player));

        given(transferRepository.findPlayerTransfersWithDetail(PLAYER_ID))
                .willReturn(List.of());

        // when
        PlayerTransfers response = txService.getPlayerTransfers(PLAYER_ID);

        // then
        assertThat(response.playerName()).isEqualTo("부카요 사카");
    }


    @Test
    @DisplayName("영입 팀과 방출 팀의 한글 이름이 존재하면 한글 이름을 반환한다")
    void getPlayerTransfers_koreanTeamNames() {

        // given
        inTeam.assignKoTeamName("첼시");
        outTeam.assignKoTeamName("아스널");

        Transfer transfer = Transfer.createTransfer(
                player,
                inTeam,
                outTeam,
                "Loan",
                TRANSFER_DATE
        );

        given(playerRepository.findById(PLAYER_ID))
                .willReturn(Optional.of(player));

        given(transferRepository.findPlayerTransfersWithDetail(PLAYER_ID))
                .willReturn(List.of(transfer));

        // when
        PlayerTransfers response = txService.getPlayerTransfers(PLAYER_ID);

        // then
        assertThat(response.transfers()).hasSize(1);

        PlayerTransferItem item = response.transfers().get(0);

        assertThat(item.inTeamName()).isEqualTo("첼시");
        assertThat(item.outTeamName()).isEqualTo("아스널");
    }


    @Test
    @DisplayName("여러 이적 이력을 DTO로 변환하면서 조회 순서를 유지한다")
    void getPlayerTransfers_multipleTransfers() {

        // given
        Team liverpool = createTeam(30L, 40L, "Liverpool");

        Transfer latestTransfer = Transfer.createTransfer(
                player,
                liverpool,
                inTeam,
                "Free",
                LocalDate.of(2026, 7, 1)
        );

        Transfer middleTransfer = Transfer.createTransfer(
                player,
                inTeam,
                outTeam,
                "Loan",
                LocalDate.of(2025, 7, 1)
        );

        Transfer oldestTransfer = Transfer.createTransfer(
                player,
                outTeam,
                liverpool,
                "€ 50M",
                LocalDate.of(2024, 7, 1)
        );

        given(playerRepository.findById(PLAYER_ID))
                .willReturn(Optional.of(player));

        given(transferRepository.findPlayerTransfersWithDetail(PLAYER_ID))
                .willReturn(List.of(
                        latestTransfer,
                        middleTransfer,
                        oldestTransfer
                ));

        // when
        PlayerTransfers response = txService.getPlayerTransfers(PLAYER_ID);

        // then
        assertThat(response.transfers()).hasSize(3);

        assertThat(response.transfers())
                .extracting(PlayerTransferItem::date)
                .containsExactly(
                        LocalDate.of(2026, 7, 1),
                        LocalDate.of(2025, 7, 1),
                        LocalDate.of(2024, 7, 1)
                );

        assertThat(response.transfers())
                .extracting(PlayerTransferItem::inTeamName)
                .containsExactly(
                        "Liverpool",
                        "Chelsea",
                        "Arsenal"
                );

        assertThat(response.transfers())
                .extracting(PlayerTransferItem::outTeamName)
                .containsExactly(
                        "Chelsea",
                        "Arsenal",
                        "Liverpool"
                );

        assertThat(response.transfers())
                .extracting(PlayerTransferItem::type)
                .containsExactly(
                        "Free",
                        "Loan",
                        "€ 50M"
                );

        verify(playerRepository, times(1))
                .findById(PLAYER_ID);

        verify(transferRepository, times(1))
                .findPlayerTransfersWithDetail(PLAYER_ID);
    }


// ================================================
// getTransfer
// ================================================

    @Test
    @DisplayName("이적 ID로 선수와 영입 팀, 방출 팀의 상세 정보를 반환한다")
    void getTransfer_success() {

        // given
        Long transferId = 100L;

        Transfer transfer = Transfer.createTransfer(
                player,
                inTeam,
                outTeam,
                "Loan",
                TRANSFER_DATE
        );

        ReflectionTestUtils.setField(
                transfer, "id", transferId
        );

        given(transferRepository.findByIdWithDetail(transferId))
                .willReturn(Optional.of(transfer));

        // when
        TransferDetail response = txService.getTransfer(transferId);

        // then
        assertThat(response.transferId()).isEqualTo(100L);

        assertThat(response.playerId()).isEqualTo(1L);
        assertThat(response.playerName()).isEqualTo("Saka");
        assertThat(response.playerPhotoUrl()).isEqualTo(
                "https://media.api-sports.io/football/players/100.png"
        );

        assertThat(response.inTeamId()).isEqualTo(10L);
        assertThat(response.inTeamName()).isEqualTo("Chelsea");
        assertThat(response.inTeamPhotoUrl()).isEqualTo(
                "https://media.api-sports.io/football/teams/49.png"
        );

        assertThat(response.outTeamId()).isEqualTo(20L);
        assertThat(response.outTeamName()).isEqualTo("Arsenal");
        assertThat(response.outTeamPhotoUrl()).isEqualTo(
                "https://media.api-sports.io/football/teams/42.png"
        );

        assertThat(response.date()).isEqualTo(TRANSFER_DATE);
        assertThat(response.type()).isEqualTo("Loan");

        verify(transferRepository).findByIdWithDetail(transferId);

        verifyNoInteractions(
                playerRepository,
                teamRepository,
                transferQueryRepository
        );
    }


    @Test
    @DisplayName("존재하지 않는 이적 ID로 조회하면 예외가 발생한다")
    void getTransfer_notFound() {

        // given
        Long transferId = 100L;

        given(transferRepository.findByIdWithDetail(transferId))
                .willReturn(Optional.empty());

        // when & then
        assertThatThrownBy(() -> txService.getTransfer(transferId))
                .isInstanceOf(NotFoundTransferException.class);

        verify(transferRepository).findByIdWithDetail(transferId);

        verifyNoInteractions(
                playerRepository,
                teamRepository,
                transferQueryRepository
        );
    }


    @Test
    @DisplayName("선수의 한글 이름이 존재하면 한글 이름을 반환한다")
    void getTransfer_koreanPlayerName() {

        // given
        Long transferId = 100L;

        player.assignKoPlayerName("부카요 사카");

        Transfer transfer = Transfer.createTransfer(
                player,
                inTeam,
                outTeam,
                "Loan",
                TRANSFER_DATE
        );

        ReflectionTestUtils.setField(
                transfer, "id", transferId
        );

        given(transferRepository.findByIdWithDetail(transferId))
                .willReturn(Optional.of(transfer));

        // when
        TransferDetail response = txService.getTransfer(transferId);

        // then
        assertThat(response.playerName())
                .isEqualTo("부카요 사카");

        assertThat(response.playerPhotoUrl()).isEqualTo(
                "https://media.api-sports.io/football/players/100.png"
        );
    }


    @Test
    @DisplayName("영입 팀과 방출 팀의 한글 이름이 존재하면 한글 이름을 반환한다")
    void getTransfer_koreanTeamNames() {

        // given
        Long transferId = 100L;

        inTeam.assignKoTeamName("첼시");
        outTeam.assignKoTeamName("아스널");

        Transfer transfer = Transfer.createTransfer(
                player,
                inTeam,
                outTeam,
                "Loan",
                TRANSFER_DATE
        );

        ReflectionTestUtils.setField(
                transfer, "id", transferId
        );

        given(transferRepository.findByIdWithDetail(transferId))
                .willReturn(Optional.of(transfer));

        // when
        TransferDetail response = txService.getTransfer(transferId);

        // then
        assertThat(response.inTeamName()).isEqualTo("첼시");
        assertThat(response.outTeamName()).isEqualTo("아스널");

        assertThat(response.inTeamPhotoUrl()).isEqualTo(
                "https://media.api-sports.io/football/teams/49.png"
        );

        assertThat(response.outTeamPhotoUrl()).isEqualTo(
                "https://media.api-sports.io/football/teams/42.png"
        );
    }


    @Test
    @DisplayName("한글 이름이 없는 연관 엔티티는 영문 이름을 반환한다")
    void getTransfer_mixedDisplayNames() {

        // given
        Long transferId = 100L;

        player.assignKoPlayerName("부카요 사카");
        inTeam.assignKoTeamName("첼시");

        Transfer transfer = Transfer.createTransfer(
                player,
                inTeam,
                outTeam,
                "Free",
                TRANSFER_DATE
        );

        ReflectionTestUtils.setField(
                transfer, "id", transferId
        );

        given(transferRepository.findByIdWithDetail(transferId))
                .willReturn(Optional.of(transfer));

        // when
        TransferDetail response = txService.getTransfer(transferId);

        // then
        assertThat(response.playerName())
                .isEqualTo("부카요 사카");

        assertThat(response.inTeamName())
                .isEqualTo("첼시");

        assertThat(response.outTeamName())
                .isEqualTo("Arsenal");

        assertThat(response.type())
                .isEqualTo("Free");
    }

// ================================================
// getTransfers
// ================================================

    @Test
    @DisplayName("전체 이적 정보를 DTO로 변환하여 반환한다")
    void getTransfers_success() {

        // given
        Pageable pageable = PageRequest.of(0, 10);

        Transfer transfer = createTransfer(
                100L, "Loan", TRANSFER_DATE
        );

        Slice<Transfer> slice = new SliceImpl<>(
                List.of(transfer),
                pageable,
                false
        );

        given(transferQueryRepository.findTransfers(
                pageable, null, null, null
        )).willReturn(slice);

        // when
        AllTransfersDetails response = txService.getTransfers(pageable, null, null, null);

        // then
        assertThat(response.transfers()).hasSize(1);
        assertThat(response.hasNext()).isFalse();
        assertThat(response.hasPrevious()).isFalse();

        TransferDetail detail = response.transfers().getFirst();

        assertThat(detail.transferId()).isEqualTo(100L);

        assertThat(detail.playerId()).isEqualTo(1L);
        assertThat(detail.playerName()).isEqualTo("Saka");
        assertThat(detail.playerPhotoUrl()).isEqualTo(
                "https://media.api-sports.io/football/players/100.png"
        );

        assertThat(detail.inTeamId()).isEqualTo(10L);
        assertThat(detail.inTeamName()).isEqualTo("Chelsea");
        assertThat(detail.inTeamPhotoUrl()).isEqualTo(
                "https://media.api-sports.io/football/teams/49.png"
        );

        assertThat(detail.outTeamId()).isEqualTo(20L);
        assertThat(detail.outTeamName()).isEqualTo("Arsenal");
        assertThat(detail.outTeamPhotoUrl()).isEqualTo(
                "https://media.api-sports.io/football/teams/42.png"
        );

        assertThat(detail.date()).isEqualTo(TRANSFER_DATE);
        assertThat(detail.type()).isEqualTo("Loan");

        verify(transferQueryRepository).findTransfers(
                pageable, null, null, null
        );

        verifyNoInteractions(
                playerRepository,
                teamRepository,
                transferRepository
        );
    }


    @Test
    @DisplayName("조회된 이적 정보가 없으면 빈 리스트를 반환한다")
    void getTransfers_empty() {

        // given
        Pageable pageable = PageRequest.of(0, 10);

        Slice<Transfer> slice = new SliceImpl<>(
                List.of(),
                pageable,
                false
        );

        given(transferQueryRepository.findTransfers(
                pageable, null, null, null
        )).willReturn(slice);

        // when
        AllTransfersDetails response =
                txService.getTransfers(pageable, null, null, null);

        // then
        assertThat(response.transfers()).isEmpty();
        assertThat(response.hasNext()).isFalse();
        assertThat(response.hasPrevious()).isFalse();
    }


    @ParameterizedTest
    @CsvSource({
            "0, false, false",
            "0, true, false",
            "1, true, true",
            "1, false, true"
    })
    @DisplayName("Slice의 페이지네이션 정보를 응답 DTO에 그대로 전달한다")
    void getTransfers_pagination(
            int page,
            boolean hasNext,
            boolean expectedHasPrevious
    ) {

        // given
        Pageable pageable = PageRequest.of(page, 1);

        Transfer transfer = createTransfer(
                100L, "Loan", TRANSFER_DATE
        );

        Slice<Transfer> slice = new SliceImpl<>(
                List.of(transfer),
                pageable,
                hasNext
        );

        given(transferQueryRepository.findTransfers(
                pageable, null, null, null
        )).willReturn(slice);

        // when
        AllTransfersDetails response =
                txService.getTransfers(pageable, null, null, null);

        // then
        assertThat(response.transfers()).hasSize(1);

        assertThat(response.hasNext())
                .isEqualTo(hasNext);

        assertThat(response.hasPrevious())
                .isEqualTo(expectedHasPrevious);
    }


    @Test
    @DisplayName("검색어와 리그 코드 및 팀 ID를 Repository에 전달한다")
    void getTransfers_combinedFilters() {

        // given
        Pageable pageable = PageRequest.of(0, 10);

        String keyword = "Saka";
        LeagueCode leagueCode = LeagueCode.EPL;
        Long teamId = 10L;

        Transfer transfer = createTransfer(
                100L, "Loan", TRANSFER_DATE
        );

        Slice<Transfer> slice = new SliceImpl<>(
                List.of(transfer),
                pageable,
                false
        );

        given(transferQueryRepository.findTransfers(
                pageable, keyword, leagueCode, teamId
        )).willReturn(slice);

        // when
        AllTransfersDetails response = txService.getTransfers(
                pageable,
                keyword,
                leagueCode,
                teamId
        );

        // then
        assertThat(response.transfers()).hasSize(1);

        verify(transferQueryRepository, times(1))
                .findTransfers(
                        pageable,
                        keyword,
                        leagueCode,
                        teamId
                );

        verifyNoInteractions(
                playerRepository,
                teamRepository,
                transferRepository
        );
    }


    @Test
    @DisplayName("여러 이적 정보를 DTO로 변환하면서 기존 조회 순서를 유지한다")
    void getTransfers_multipleTransfers() {

        // given
        Pageable pageable = PageRequest.of(0, 10);

        Transfer transfer1 = createTransfer(
                300L,
                "Free",
                LocalDate.of(2026, 7, 1)
        );

        Transfer transfer2 = createTransfer(
                200L,
                "Loan",
                LocalDate.of(2025, 7, 1)
        );

        Transfer transfer3 = createTransfer(
                100L,
                "€ 50M",
                LocalDate.of(2024, 7, 1)
        );

        Slice<Transfer> slice = new SliceImpl<>(
                List.of(transfer1, transfer2, transfer3),
                pageable,
                false
        );

        given(transferQueryRepository.findTransfers(
                pageable, null, null, null
        )).willReturn(slice);

        // when
        AllTransfersDetails response =
                txService.getTransfers(pageable, null, null, null);

        // then
        assertThat(response.transfers())
                .extracting(TransferDetail::transferId)
                .containsExactly(300L, 200L, 100L);

        assertThat(response.transfers())
                .extracting(TransferDetail::date)
                .containsExactly(
                        LocalDate.of(2026, 7, 1),
                        LocalDate.of(2025, 7, 1),
                        LocalDate.of(2024, 7, 1)
                );

        assertThat(response.transfers())
                .extracting(TransferDetail::type)
                .containsExactly("Free", "Loan", "€ 50M");
    }


    @Test
    @DisplayName("조회 범위를 초과한 페이지는 빈 리스트와 hasPrevious를 반환한다")
    void getTransfers_pageOutOfRange() {

        // given
        Pageable pageable = PageRequest.of(5, 10);

        Slice<Transfer> slice = new SliceImpl<>(
                List.of(),
                pageable,
                false
        );

        given(transferQueryRepository.findTransfers(
                pageable, null, null, null
        )).willReturn(slice);

        // when
        AllTransfersDetails response =
                txService.getTransfers(pageable, null, null, null);

        // then
        assertThat(response.transfers()).isEmpty();
        assertThat(response.hasNext()).isFalse();
        assertThat(response.hasPrevious()).isTrue();
    }


    @Test
    @DisplayName("선수와 팀의 한글 이름이 존재하면 한글 이름을 반환한다")
    void getTransfers_koreanDisplayNames() {

        // given
        player.assignKoPlayerName("부카요 사카");
        inTeam.assignKoTeamName("첼시");
        outTeam.assignKoTeamName("아스널");

        Pageable pageable = PageRequest.of(0, 10);

        Transfer transfer = createTransfer(
                100L, "Loan", TRANSFER_DATE
        );

        Slice<Transfer> slice = new SliceImpl<>(
                List.of(transfer),
                pageable,
                false
        );

        given(transferQueryRepository.findTransfers(
                pageable, null, null, null
        )).willReturn(slice);

        // when
        AllTransfersDetails response =
                txService.getTransfers(pageable, null, null, null);

        // then
        TransferDetail detail = response.transfers().getFirst();

        assertThat(detail.playerName())
                .isEqualTo("부카요 사카");

        assertThat(detail.inTeamName())
                .isEqualTo("첼시");

        assertThat(detail.outTeamName())
                .isEqualTo("아스널");
    }

// ================================================
// getTeamTransfers
// ================================================

    @Test
    @DisplayName("존재하는 팀의 이적 정보를 반환한다")
    void getTeamTransfers_success() {

        // given
        Long teamId = 10L;
        Pageable pageable = PageRequest.of(0, 10);

        Transfer transfer = createTransfer(
                100L,
                "Loan",
                TRANSFER_DATE
        );

        Slice<Transfer> slice = new SliceImpl<>(
                List.of(transfer),
                pageable,
                false
        );

        given(teamRepository.existsById(teamId))
                .willReturn(true);

        given(transferQueryRepository.findTransfers(
                pageable, null, null, teamId
        )).willReturn(slice);

        // when
        AllTransfersDetails response = txService.getTeamTransfers(teamId, pageable, null);

        // then
        assertThat(response.transfers()).hasSize(1);

        TransferDetail detail = response.transfers().getFirst();

        assertThat(detail.transferId()).isEqualTo(100L);
        assertThat(detail.inTeamId()).isEqualTo(teamId);
        assertThat(detail.playerName()).isEqualTo("Saka");
        assertThat(detail.type()).isEqualTo("Loan");

        assertThat(response.hasNext()).isFalse();
        assertThat(response.hasPrevious()).isFalse();

        verify(teamRepository).existsById(teamId);

        verify(transferQueryRepository).findTransfers(
                pageable, null, null, teamId
        );

        verifyNoInteractions(
                playerRepository,
                transferRepository
        );

        verifyNoMoreInteractions(teamRepository);
    }


    @Test
    @DisplayName("존재하지 않는 팀의 이적 정보를 조회하면 예외가 발생한다")
    void getTeamTransfers_notFoundTeam() {

        // given
        Long teamId = 999L;
        Pageable pageable = PageRequest.of(0, 10);

        given(teamRepository.existsById(teamId))
                .willReturn(false);

        // when & then
        assertThatThrownBy(() ->
                txService.getTeamTransfers(
                        teamId, pageable, null
                )
        ).isInstanceOf(NotFoundTeamException.class);

        verify(teamRepository).existsById(teamId);

        verifyNoInteractions(
                transferQueryRepository,
                transferRepository,
                playerRepository
        );
    }


    @Test
    @DisplayName("팀에 이적 기록이 없으면 빈 리스트를 반환한다")
    void getTeamTransfers_emptyTransfers() {

        // given
        Long teamId = 10L;
        Pageable pageable = PageRequest.of(0, 10);

        Slice<Transfer> slice = new SliceImpl<>(
                List.of(),
                pageable,
                false
        );

        given(teamRepository.existsById(teamId))
                .willReturn(true);

        given(transferQueryRepository.findTransfers(
                pageable, null, null, teamId
        )).willReturn(slice);

        // when
        AllTransfersDetails response =
                txService.getTeamTransfers(
                        teamId, pageable, null
                );

        // then
        assertThat(response.transfers()).isEmpty();
        assertThat(response.hasNext()).isFalse();
        assertThat(response.hasPrevious()).isFalse();

        verify(teamRepository).existsById(teamId);

        verify(transferQueryRepository).findTransfers(
                pageable, null, null, teamId
        );
    }


    @Test
    @DisplayName("팀 ID와 검색어를 조회 조건으로 전달하고 리그 조건은 적용하지 않는다")
    void getTeamTransfers_keywordFilter() {

        // given
        Long teamId = 10L;
        String keyword = "Saka";

        Pageable pageable = PageRequest.of(0, 10);

        Transfer transfer = createTransfer(
                100L,
                "Loan",
                TRANSFER_DATE
        );

        Slice<Transfer> slice = new SliceImpl<>(
                List.of(transfer),
                pageable,
                false
        );

        given(teamRepository.existsById(teamId))
                .willReturn(true);

        given(transferQueryRepository.findTransfers(
                pageable, keyword, null, teamId
        )).willReturn(slice);

        // when
        AllTransfersDetails response =
                txService.getTeamTransfers(
                        teamId, pageable, keyword
                );

        // then
        assertThat(response.transfers()).hasSize(1);

        verify(teamRepository).existsById(teamId);

        verify(transferQueryRepository).findTransfers(
                pageable, keyword, null, teamId
        );
    }


    @ParameterizedTest
    @CsvSource({
            "0, false, false",
            "0, true, false",
            "1, true, true",
            "1, false, true"
    })
    @DisplayName("팀별 이적 조회에서도 Slice 페이지네이션 정보를 유지한다")
    void getTeamTransfers_pagination(
            int page,
            boolean hasNext,
            boolean expectedHasPrevious
    ) {

        // given
        Long teamId = 10L;
        Pageable pageable = PageRequest.of(page, 1);

        Transfer transfer = createTransfer(
                100L,
                "Loan",
                TRANSFER_DATE
        );

        Slice<Transfer> slice = new SliceImpl<>(
                List.of(transfer),
                pageable,
                hasNext
        );

        given(teamRepository.existsById(teamId))
                .willReturn(true);

        given(transferQueryRepository.findTransfers(
                pageable, null, null, teamId
        )).willReturn(slice);

        // when
        AllTransfersDetails response =
                txService.getTeamTransfers(
                        teamId, pageable, null
                );

        // then
        assertThat(response.transfers()).hasSize(1);

        assertThat(response.hasNext())
                .isEqualTo(hasNext);

        assertThat(response.hasPrevious())
                .isEqualTo(expectedHasPrevious);
    }


    @Test
    @DisplayName("팀 존재 여부를 검증한 이후 이적 정보를 조회한다")
    void getTeamTransfers_executionOrder() {

        // given
        Long teamId = 10L;
        Pageable pageable = PageRequest.of(0, 10);

        Slice<Transfer> slice = new SliceImpl<>(
                List.of(),
                pageable,
                false
        );

        given(teamRepository.existsById(teamId))
                .willReturn(true);

        given(transferQueryRepository.findTransfers(
                pageable, null, null, teamId
        )).willReturn(slice);

        // when
        txService.getTeamTransfers(
                teamId, pageable, null
        );

        // then
        var order = inOrder(
                teamRepository,
                transferQueryRepository
        );

        order.verify(teamRepository)
                .existsById(teamId);

        order.verify(transferQueryRepository)
                .findTransfers(
                        pageable, null, null, teamId
                );

        order.verifyNoMoreInteractions();
    }







    // ================================================
    // Test Fixture
    // ================================================

    private Player createPlayer(
            Long id,
            Long apiFootballId,
            String playerName
    ) {
        Player player =
                Player.createPlayer(playerName, apiFootballId);

        ReflectionTestUtils.setField(player, "id", id);

        return player;
    }


    private Team createTeam(
            Long id,
            Long apiFootballId,
            String teamName
    ) {
        Team team =
                Team.createTeam(teamName, apiFootballId);

        ReflectionTestUtils.setField(team, "id", id);

        return team;
    }

    private Transfer createTransfer(
            Long transferId,
            String transferType,
            LocalDate transferDate
    ) {
        Transfer transfer = Transfer.createTransfer(
                player,
                inTeam,
                outTeam,
                transferType,
                transferDate
        );

        ReflectionTestUtils.setField(
                transfer, "id", transferId
        );

        return transfer;
    }
}