package com.dhoon.transfertracker.internal.transfer.sync.service.impl;

import com.dhoon.transfertracker.internal.player.domain.Player;
import com.dhoon.transfertracker.internal.player.repository.PlayerRepository;
import com.dhoon.transfertracker.internal.sync.transfer.service.impl.TransferSyncTxService;
import com.dhoon.transfertracker.internal.team.domain.Team;
import com.dhoon.transfertracker.internal.team.repository.TeamRepository;
import com.dhoon.transfertracker.internal.transfer.domain.Transfer;
import com.dhoon.transfertracker.internal.transfer.repository.TransferRepository;
import com.dhoon.transfertracker.internal.sync.transfer.dto.record.PlayerTransferItem;
import com.dhoon.transfertracker.internal.sync.transfer.dto.record.PlayerTransferSyncData;
import com.dhoon.transfertracker.internal.sync.transfer.dto.record.PlayerTransferTeamSyncData;
import com.dhoon.transfertracker.internal.sync.transfer.dto.record.PlayerTransfers;
import com.dhoon.transfertracker.internal.sync.transfer.dto.record.TransferPlayerSyncData;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.BDDMockito.*;

@ExtendWith(MockitoExtension.class)
class TransferSyncTxServiceTest {

    private static final Long PLAYER_ID = 1L;
    private static final Long PLAYER_API_ID = 100L;

    private static final Long IN_TEAM_ID = 10L;
    private static final Long IN_TEAM_API_ID = 49L;

    private static final Long OUT_TEAM_ID = 20L;
    private static final Long OUT_TEAM_API_ID = 42L;

    private static final LocalDate TRANSFER_DATE =
            LocalDate.of(2026, 7, 1);

    private static final String TRANSFER_TYPE = "Loan";

    @Mock
    private TransferRepository transferRepository;

    @Mock
    private PlayerRepository playerRepository;

    @Mock
    private TeamRepository teamRepository;

    @InjectMocks
    private TransferSyncTxService transferSyncTxService;

    private Player player;

    private Team inTeam;

    private Team outTeam;

    private PlayerTransferSyncData transferSyncData;


    @BeforeEach
    void setUp() {

        player = createPlayer(
                PLAYER_ID,
                PLAYER_API_ID,
                "Saka"
        );

        inTeam = createTeam(
                IN_TEAM_ID,
                IN_TEAM_API_ID,
                "Chelsea"
        );

        outTeam = createTeam(
                OUT_TEAM_ID,
                OUT_TEAM_API_ID,
                "Arsenal"
        );

        transferSyncData = createTransferSyncData(
                TRANSFER_DATE,
                TRANSFER_TYPE,
                IN_TEAM_API_ID,
                "Chelsea",
                OUT_TEAM_API_ID,
                "Arsenal"
        );
    }


    // ================================================
    // 기존 데이터 재사용
    // ================================================

    @Test
    @DisplayName("선수, 팀, 이적 기록이 모두 존재하면 기존 데이터를 재사용한다")
    void syncPlayerTransfers_allExisting() {

        // given
        Transfer existingTransfer = createTransfer(
                1000L,
                player,
                inTeam,
                outTeam,
                TRANSFER_TYPE,
                TRANSFER_DATE
        );

        TransferPlayerSyncData syncData =
                createPlayerSyncData(List.of(transferSyncData));

        mockExistingPlayer();
        mockExistingTeams();

        given(transferRepository.findTransferWithTeams(
                IN_TEAM_ID,
                OUT_TEAM_ID,
                PLAYER_ID,
                TRANSFER_DATE
        )).willReturn(Optional.of(existingTransfer));

        // when
        PlayerTransfers response =
                transferSyncTxService.syncPlayerTransfers(syncData);

        // then
        assertThat(response.playerId()).isEqualTo(PLAYER_ID);
        assertThat(response.playerName()).isEqualTo("Saka");

        assertThat(response.playerTransfers())
                .containsExactly(
                        PlayerTransferItem.create(existingTransfer)
                );

        verify(playerRepository, never()).save(any(Player.class));
        verify(teamRepository, never()).save(any(Team.class));
        verify(transferRepository, never()).save(any(Transfer.class));
    }


    // ================================================
    // Player 저장
    // ================================================

    @Test
    @DisplayName("선수가 존재하지 않으면 신규 선수를 저장한다")
    void syncPlayerTransfers_newPlayer() {

        // given
        TransferPlayerSyncData syncData =
                createPlayerSyncData(List.of(transferSyncData));

        given(playerRepository.findByApiFootballId(PLAYER_API_ID))
                .willReturn(Optional.empty());

        given(playerRepository.save(any(Player.class)))
                .willAnswer(invocation -> {

                    Player savedPlayer = invocation.getArgument(0);

                    ReflectionTestUtils.setField(
                            savedPlayer,
                            "id",
                            PLAYER_ID
                    );

                    return savedPlayer;
                });

        mockExistingTeams();
        mockNewTransfer(TRANSFER_DATE);

        // when
        PlayerTransfers response =
                transferSyncTxService.syncPlayerTransfers(syncData);

        // then
        ArgumentCaptor<Player> playerCaptor =
                ArgumentCaptor.forClass(Player.class);

        verify(playerRepository).save(playerCaptor.capture());

        Player savedPlayer = playerCaptor.getValue();

        assertThat(savedPlayer.getApiFootballId())
                .isEqualTo(PLAYER_API_ID);

        assertThat(savedPlayer.getPlayerName())
                .isEqualTo("Saka");

        assertThat(response.playerId()).isEqualTo(PLAYER_ID);
        assertThat(response.playerName()).isEqualTo("Saka");

        assertThat(response.playerTransfers()).hasSize(1);

        verify(teamRepository, never()).save(any(Team.class));

        verify(transferRepository).save(any(Transfer.class));
    }


    @Test
    @DisplayName("기존 선수의 이름을 외부 API 응답으로 변경하지 않는다")
    void syncPlayerTransfers_preserveExistingPlayerName() {

        // given
        TransferPlayerSyncData syncData =
                new TransferPlayerSyncData(
                        PLAYER_API_ID,
                        "Changed Player Name",
                        List.of()
                );

        mockExistingPlayer();

        // when
        PlayerTransfers response =
                transferSyncTxService.syncPlayerTransfers(syncData);

        // then
        assertThat(player.getPlayerName()).isEqualTo("Saka");

        assertThat(response.playerName()).isEqualTo("Saka");

        verify(playerRepository, never()).save(any(Player.class));

        verifyNoInteractions(teamRepository, transferRepository);
    }


    // ================================================
    // Team 저장
    // ================================================

    @Test
    @DisplayName("영입 팀이 존재하지 않으면 영입 팀만 신규 저장한다")
    void syncPlayerTransfers_newInTeam() {

        // given
        TransferPlayerSyncData syncData =
                createPlayerSyncData(List.of(transferSyncData));

        mockExistingPlayer();

        given(teamRepository.findByApiFootballId(IN_TEAM_API_ID))
                .willReturn(Optional.empty());

        given(teamRepository.findByApiFootballId(OUT_TEAM_API_ID))
                .willReturn(Optional.of(outTeam));

        given(teamRepository.save(any(Team.class)))
                .willAnswer(invocation -> {

                    Team savedTeam = invocation.getArgument(0);

                    ReflectionTestUtils.setField(
                            savedTeam,
                            "id",
                            IN_TEAM_ID
                    );

                    return savedTeam;
                });

        mockNewTransfer(TRANSFER_DATE);

        // when
        PlayerTransfers response =
                transferSyncTxService.syncPlayerTransfers(syncData);

        // then
        ArgumentCaptor<Team> teamCaptor =
                ArgumentCaptor.forClass(Team.class);

        verify(teamRepository).save(teamCaptor.capture());

        Team savedTeam = teamCaptor.getValue();

        assertThat(savedTeam.getApiFootballId())
                .isEqualTo(IN_TEAM_API_ID);

        assertThat(savedTeam.getTeamName())
                .isEqualTo("Chelsea");

        assertThat(response.playerTransfers()).hasSize(1);

        assertThat(response.playerTransfers().getFirst().inTeamId())
                .isEqualTo(IN_TEAM_ID);

        verify(playerRepository, never()).save(any(Player.class));

        verify(transferRepository).save(any(Transfer.class));
    }


    @Test
    @DisplayName("방출 팀이 존재하지 않으면 방출 팀만 신규 저장한다")
    void syncPlayerTransfers_newOutTeam() {

        // given
        TransferPlayerSyncData syncData =
                createPlayerSyncData(List.of(transferSyncData));

        mockExistingPlayer();

        given(teamRepository.findByApiFootballId(IN_TEAM_API_ID))
                .willReturn(Optional.of(inTeam));

        given(teamRepository.findByApiFootballId(OUT_TEAM_API_ID))
                .willReturn(Optional.empty());

        given(teamRepository.save(any(Team.class)))
                .willAnswer(invocation -> {

                    Team savedTeam = invocation.getArgument(0);

                    ReflectionTestUtils.setField(
                            savedTeam,
                            "id",
                            OUT_TEAM_ID
                    );

                    return savedTeam;
                });

        mockNewTransfer(TRANSFER_DATE);

        // when
        PlayerTransfers response =
                transferSyncTxService.syncPlayerTransfers(syncData);

        // then
        ArgumentCaptor<Team> teamCaptor =
                ArgumentCaptor.forClass(Team.class);

        verify(teamRepository).save(teamCaptor.capture());

        Team savedTeam = teamCaptor.getValue();

        assertThat(savedTeam.getApiFootballId())
                .isEqualTo(OUT_TEAM_API_ID);

        assertThat(savedTeam.getTeamName())
                .isEqualTo("Arsenal");

        assertThat(response.playerTransfers()).hasSize(1);

        assertThat(response.playerTransfers().getFirst().outTeamId())
                .isEqualTo(OUT_TEAM_ID);

        verify(playerRepository, never()).save(any(Player.class));

        verify(transferRepository).save(any(Transfer.class));
    }


    @Test
    @DisplayName("영입 팀과 방출 팀이 모두 존재하지 않으면 두 팀을 신규 저장한다")
    void syncPlayerTransfers_bothNewTeams() {

        // given
        TransferPlayerSyncData syncData =
                createPlayerSyncData(List.of(transferSyncData));

        mockExistingPlayer();
        mockNewTeams();
        mockNewTransfer(TRANSFER_DATE);

        // when
        PlayerTransfers response =
                transferSyncTxService.syncPlayerTransfers(syncData);

        // then
        ArgumentCaptor<Team> teamCaptor =
                ArgumentCaptor.forClass(Team.class);

        verify(teamRepository, times(2))
                .save(teamCaptor.capture());

        List<Team> savedTeams = teamCaptor.getAllValues();

        assertThat(savedTeams)
                .extracting(Team::getApiFootballId)
                .containsExactly(
                        IN_TEAM_API_ID,
                        OUT_TEAM_API_ID
                );

        assertThat(savedTeams)
                .extracting(Team::getTeamName)
                .containsExactly(
                        "Chelsea",
                        "Arsenal"
                );

        PlayerTransferItem item =
                response.playerTransfers().getFirst();

        assertThat(item.inTeamId()).isEqualTo(IN_TEAM_ID);
        assertThat(item.outTeamId()).isEqualTo(OUT_TEAM_ID);

        verify(transferRepository).save(any(Transfer.class));
    }


    @Test
    @DisplayName("기존 팀 이름을 외부 API 응답으로 변경하지 않는다")
    void syncPlayerTransfers_preserveExistingTeamName() {

        // given
        PlayerTransferSyncData changedTransferData =
                createTransferSyncData(
                        TRANSFER_DATE,
                        TRANSFER_TYPE,
                        IN_TEAM_API_ID,
                        "Changed Chelsea",
                        OUT_TEAM_API_ID,
                        "Changed Arsenal"
                );

        TransferPlayerSyncData syncData =
                createPlayerSyncData(List.of(changedTransferData));

        mockExistingPlayer();
        mockExistingTeams();
        mockNewTransfer(TRANSFER_DATE);

        // when
        PlayerTransfers response =
                transferSyncTxService.syncPlayerTransfers(syncData);

        // then
        assertThat(inTeam.getTeamName()).isEqualTo("Chelsea");
        assertThat(outTeam.getTeamName()).isEqualTo("Arsenal");

        PlayerTransferItem item =
                response.playerTransfers().getFirst();

        assertThat(item.inTeamName()).isEqualTo("Chelsea");
        assertThat(item.outTeamName()).isEqualTo("Arsenal");

        verify(teamRepository, never()).save(any(Team.class));
    }


    // ================================================
    // Transfer 저장
    // ================================================

    @Test
    @DisplayName("이적 기록이 존재하지 않으면 신규 이적 기록을 저장한다")
    void syncPlayerTransfers_newTransfer() {

        // given
        TransferPlayerSyncData syncData =
                createPlayerSyncData(List.of(transferSyncData));

        mockExistingPlayer();
        mockExistingTeams();
        mockNewTransfer(TRANSFER_DATE);

        // when
        PlayerTransfers response =
                transferSyncTxService.syncPlayerTransfers(syncData);

        // then
        ArgumentCaptor<Transfer> transferCaptor =
                ArgumentCaptor.forClass(Transfer.class);

        verify(transferRepository).save(transferCaptor.capture());

        Transfer savedTransfer = transferCaptor.getValue();

        assertThat(savedTransfer.getPlayer()).isSameAs(player);
        assertThat(savedTransfer.getInTeam()).isSameAs(inTeam);
        assertThat(savedTransfer.getOutTeam()).isSameAs(outTeam);

        assertThat(savedTransfer.getTransferDate())
                .isEqualTo(TRANSFER_DATE);

        assertThat(savedTransfer.getTransferType())
                .isEqualTo(TRANSFER_TYPE);

        assertThat(response.playerTransfers())
                .containsExactly(
                        PlayerTransferItem.create(savedTransfer)
                );

        verify(playerRepository, never()).save(any(Player.class));
        verify(teamRepository, never()).save(any(Team.class));
    }


    @Test
    @DisplayName("선수, 팀, 이적 기록이 모두 존재하지 않으면 모두 신규 저장한다")
    void syncPlayerTransfers_allNew() {

        // given
        TransferPlayerSyncData syncData =
                createPlayerSyncData(List.of(transferSyncData));

        given(playerRepository.findByApiFootballId(PLAYER_API_ID))
                .willReturn(Optional.empty());

        given(playerRepository.save(any(Player.class)))
                .willAnswer(invocation -> {

                    Player savedPlayer = invocation.getArgument(0);

                    ReflectionTestUtils.setField(
                            savedPlayer,
                            "id",
                            PLAYER_ID
                    );

                    return savedPlayer;
                });

        mockNewTeams();
        mockNewTransfer(TRANSFER_DATE);

        // when
        PlayerTransfers response =
                transferSyncTxService.syncPlayerTransfers(syncData);

        // then
        verify(playerRepository, times(1))
                .save(any(Player.class));

        verify(teamRepository, times(2))
                .save(any(Team.class));

        verify(transferRepository, times(1))
                .save(any(Transfer.class));

        assertThat(response.playerId()).isEqualTo(PLAYER_ID);

        assertThat(response.playerTransfers()).hasSize(1);

        PlayerTransferItem item =
                response.playerTransfers().getFirst();

        assertThat(item.inTeamId()).isEqualTo(IN_TEAM_ID);
        assertThat(item.outTeamId()).isEqualTo(OUT_TEAM_ID);
        assertThat(item.transferDate()).isEqualTo(TRANSFER_DATE);
        assertThat(item.transferType()).isEqualTo(TRANSFER_TYPE);
    }


    // ================================================
    // Insert Only 정책
    // ================================================

    @Test
    @DisplayName("기존 이적 기록의 이적 유형이 달라도 기존 데이터를 유지한다")
    void syncPlayerTransfers_preserveExistingTransferType() {

        // given
        Transfer existingTransfer = createTransfer(
                1000L,
                player,
                inTeam,
                outTeam,
                "Free",
                TRANSFER_DATE
        );

        TransferPlayerSyncData syncData =
                createPlayerSyncData(List.of(transferSyncData));

        mockExistingPlayer();
        mockExistingTeams();

        given(transferRepository.findTransferWithTeams(
                IN_TEAM_ID,
                OUT_TEAM_ID,
                PLAYER_ID,
                TRANSFER_DATE
        )).willReturn(Optional.of(existingTransfer));

        // when
        PlayerTransfers response =
                transferSyncTxService.syncPlayerTransfers(syncData);

        // then
        assertThat(existingTransfer.getTransferType())
                .isEqualTo("Free");

        assertThat(response.playerTransfers().getFirst().transferType())
                .isEqualTo("Free");

        verify(transferRepository, never())
                .save(any(Transfer.class));
    }


    // ================================================
    // 여러 이적 기록 처리
    // ================================================

    @Test
    @DisplayName("선수의 여러 이적 기록을 모두 저장한다")
    void syncPlayerTransfers_multipleTransfers() {

        // given
        LocalDate secondDate = LocalDate.of(2024, 7, 1);

        PlayerTransferSyncData secondTransferData =
                createTransferSyncData(
                        secondDate,
                        "Free",
                        IN_TEAM_API_ID,
                        "Chelsea",
                        OUT_TEAM_API_ID,
                        "Arsenal"
                );

        TransferPlayerSyncData syncData =
                createPlayerSyncData(List.of(
                        transferSyncData,
                        secondTransferData
                ));

        mockExistingPlayer();
        mockExistingTeams();

        given(transferRepository.findTransferWithTeams(
                IN_TEAM_ID,
                OUT_TEAM_ID,
                PLAYER_ID,
                TRANSFER_DATE
        )).willReturn(Optional.empty());

        given(transferRepository.findTransferWithTeams(
                IN_TEAM_ID,
                OUT_TEAM_ID,
                PLAYER_ID,
                secondDate
        )).willReturn(Optional.empty());

        given(transferRepository.save(any(Transfer.class)))
                .willAnswer(invocation -> invocation.getArgument(0));

        // when
        PlayerTransfers response =
                transferSyncTxService.syncPlayerTransfers(syncData);

        // then
        ArgumentCaptor<Transfer> transferCaptor =
                ArgumentCaptor.forClass(Transfer.class);

        verify(transferRepository, times(2))
                .save(transferCaptor.capture());

        List<Transfer> savedTransfers =
                transferCaptor.getAllValues();

        assertThat(savedTransfers)
                .extracting(Transfer::getTransferDate)
                .containsExactly(
                        TRANSFER_DATE,
                        secondDate
                );

        assertThat(savedTransfers)
                .extracting(Transfer::getTransferType)
                .containsExactly(
                        "Loan",
                        "Free"
                );

        assertThat(savedTransfers)
                .allSatisfy(transfer ->
                        assertThat(transfer.getPlayer())
                                .isSameAs(player)
                );

        assertThat(response.playerTransfers()).hasSize(2);

        assertThat(response.playerTransfers())
                .extracting(PlayerTransferItem::transferDate)
                .containsExactly(
                        TRANSFER_DATE,
                        secondDate
                );

        verify(playerRepository, times(1))
                .findByApiFootballId(PLAYER_API_ID);

        verify(teamRepository, never()).save(any(Team.class));
    }


    @Test
    @DisplayName("기존 이적 기록과 신규 이적 기록이 혼합되면 신규 기록만 저장한다")
    void syncPlayerTransfers_existingAndNewTransfers() {

        // given
        LocalDate secondDate = LocalDate.of(2024, 7, 1);

        Transfer existingTransfer = createTransfer(
                1000L,
                player,
                inTeam,
                outTeam,
                "Loan",
                TRANSFER_DATE
        );

        PlayerTransferSyncData secondTransferData =
                createTransferSyncData(
                        secondDate,
                        "Free",
                        IN_TEAM_API_ID,
                        "Chelsea",
                        OUT_TEAM_API_ID,
                        "Arsenal"
                );

        TransferPlayerSyncData syncData =
                createPlayerSyncData(List.of(
                        transferSyncData,
                        secondTransferData
                ));

        mockExistingPlayer();
        mockExistingTeams();

        given(transferRepository.findTransferWithTeams(
                IN_TEAM_ID,
                OUT_TEAM_ID,
                PLAYER_ID,
                TRANSFER_DATE
        )).willReturn(Optional.of(existingTransfer));

        mockNewTransfer(secondDate);

        // when
        PlayerTransfers response =
                transferSyncTxService.syncPlayerTransfers(syncData);

        // then
        ArgumentCaptor<Transfer> transferCaptor =
                ArgumentCaptor.forClass(Transfer.class);

        verify(transferRepository, times(1))
                .save(transferCaptor.capture());

        Transfer savedTransfer = transferCaptor.getValue();

        assertThat(savedTransfer.getTransferDate())
                .isEqualTo(secondDate);

        assertThat(savedTransfer.getTransferType())
                .isEqualTo("Free");

        assertThat(response.playerTransfers())
                .containsExactly(
                        PlayerTransferItem.create(existingTransfer),
                        PlayerTransferItem.create(savedTransfer)
                );
    }


    @Test
    @DisplayName("여러 이적 기록이 모두 존재하면 신규 저장하지 않는다")
    void syncPlayerTransfers_allExistingTransfers() {

        // given
        LocalDate secondDate = LocalDate.of(2024, 7, 1);

        Transfer firstTransfer = createTransfer(
                1000L,
                player,
                inTeam,
                outTeam,
                "Loan",
                TRANSFER_DATE
        );

        Transfer secondTransfer = createTransfer(
                2000L,
                player,
                inTeam,
                outTeam,
                "Free",
                secondDate
        );

        PlayerTransferSyncData secondTransferData =
                createTransferSyncData(
                        secondDate,
                        "Free",
                        IN_TEAM_API_ID,
                        "Chelsea",
                        OUT_TEAM_API_ID,
                        "Arsenal"
                );

        TransferPlayerSyncData syncData =
                createPlayerSyncData(List.of(
                        transferSyncData,
                        secondTransferData
                ));

        mockExistingPlayer();
        mockExistingTeams();

        given(transferRepository.findTransferWithTeams(
                IN_TEAM_ID,
                OUT_TEAM_ID,
                PLAYER_ID,
                TRANSFER_DATE
        )).willReturn(Optional.of(firstTransfer));

        given(transferRepository.findTransferWithTeams(
                IN_TEAM_ID,
                OUT_TEAM_ID,
                PLAYER_ID,
                secondDate
        )).willReturn(Optional.of(secondTransfer));

        // when
        PlayerTransfers response =
                transferSyncTxService.syncPlayerTransfers(syncData);

        // then
        assertThat(response.playerTransfers())
                .containsExactly(
                        PlayerTransferItem.create(firstTransfer),
                        PlayerTransferItem.create(secondTransfer)
                );

        verify(playerRepository, never()).save(any(Player.class));
        verify(teamRepository, never()).save(any(Team.class));
        verify(transferRepository, never()).save(any(Transfer.class));
    }


    // ================================================
    // 빈 이적 목록
    // ================================================

    @Test
    @DisplayName("기존 선수의 이적 기록이 비어 있으면 빈 리스트를 반환한다")
    void syncPlayerTransfers_existingPlayerEmptyTransfers() {

        // given
        TransferPlayerSyncData syncData =
                createPlayerSyncData(List.of());

        mockExistingPlayer();

        // when
        PlayerTransfers response =
                transferSyncTxService.syncPlayerTransfers(syncData);

        // then
        assertThat(response.playerId()).isEqualTo(PLAYER_ID);
        assertThat(response.playerName()).isEqualTo("Saka");

        assertThat(response.playerTransfers())
                .isNotNull()
                .isEmpty();

        verify(playerRepository, never()).save(any(Player.class));

        verifyNoInteractions(teamRepository, transferRepository);
    }


    @Test
    @DisplayName("신규 선수의 이적 기록이 비어 있으면 선수만 저장한다")
    void syncPlayerTransfers_newPlayerEmptyTransfers() {

        // given
        TransferPlayerSyncData syncData =
                createPlayerSyncData(List.of());

        given(playerRepository.findByApiFootballId(PLAYER_API_ID))
                .willReturn(Optional.empty());

        given(playerRepository.save(any(Player.class)))
                .willAnswer(invocation -> {

                    Player savedPlayer = invocation.getArgument(0);

                    ReflectionTestUtils.setField(
                            savedPlayer,
                            "id",
                            PLAYER_ID
                    );

                    return savedPlayer;
                });

        // when
        PlayerTransfers response =
                transferSyncTxService.syncPlayerTransfers(syncData);

        // then
        ArgumentCaptor<Player> playerCaptor =
                ArgumentCaptor.forClass(Player.class);

        verify(playerRepository).save(playerCaptor.capture());

        assertThat(playerCaptor.getValue().getApiFootballId())
                .isEqualTo(PLAYER_API_ID);

        assertThat(response.playerId()).isEqualTo(PLAYER_ID);

        assertThat(response.playerTransfers())
                .isNotNull()
                .isEmpty();

        verifyNoInteractions(teamRepository, transferRepository);
    }


    // ================================================
    // 응답 DTO 검증
    // ================================================

    @Test
    @DisplayName("선수와 팀의 한글 이름이 존재하면 한글 이름을 우선 반환한다")
    void syncPlayerTransfers_koreanDisplayNames() {

        // given
        player.assignKoPlayerName("부카요 사카");
        inTeam.assignKoTeamName("첼시");
        outTeam.assignKoTeamName("아스널");

        TransferPlayerSyncData syncData =
                createPlayerSyncData(List.of(transferSyncData));

        mockExistingPlayer();
        mockExistingTeams();
        mockNewTransfer(TRANSFER_DATE);

        // when
        PlayerTransfers response =
                transferSyncTxService.syncPlayerTransfers(syncData);

        // then
        assertThat(response.playerName())
                .isEqualTo("부카요 사카");

        PlayerTransferItem item =
                response.playerTransfers().getFirst();

        assertThat(item.inTeamName()).isEqualTo("첼시");
        assertThat(item.outTeamName()).isEqualTo("아스널");
    }


    @Test
    @DisplayName("내부 PK와 외부 API ID를 구분하여 응답을 생성한다")
    void syncPlayerTransfers_responseIdentifiersAndLogoUrls() {

        // given
        TransferPlayerSyncData syncData =
                createPlayerSyncData(List.of(transferSyncData));

        mockExistingPlayer();
        mockExistingTeams();
        mockNewTransfer(TRANSFER_DATE);

        // when
        PlayerTransfers response =
                transferSyncTxService.syncPlayerTransfers(syncData);

        // then
        assertThat(response.playerId())
                .isEqualTo(PLAYER_ID);

        assertThat(response.playerLogoUrl())
                .isEqualTo(
                        "https://media.api-sports.io/football/players/100.png"
                );

        PlayerTransferItem item =
                response.playerTransfers().getFirst();

        assertThat(item.inTeamId())
                .isEqualTo(IN_TEAM_ID);

        assertThat(item.inTeamLogoUrl())
                .isEqualTo(
                        "https://media.api-sports.io/football/teams/49.png"
                );

        assertThat(item.outTeamId())
                .isEqualTo(OUT_TEAM_ID);

        assertThat(item.outTeamLogoUrl())
                .isEqualTo(
                        "https://media.api-sports.io/football/teams/42.png"
                );
    }


    // ================================================
    // Repository 예외 처리
    // ================================================

    @Test
    @DisplayName("선수 조회 과정에서 예외가 발생하면 이후 작업을 진행하지 않는다")
    void syncPlayerTransfers_playerLookupFailure() {

        // given
        TransferPlayerSyncData syncData =
                createPlayerSyncData(List.of(transferSyncData));

        DataIntegrityViolationException exception =
                new DataIntegrityViolationException(
                        "Player lookup failed"
                );

        given(playerRepository.findByApiFootballId(PLAYER_API_ID))
                .willThrow(exception);

        // when & then
        assertThatThrownBy(() ->
                transferSyncTxService.syncPlayerTransfers(syncData)
        ).isSameAs(exception);

        verify(playerRepository, never()).save(any(Player.class));

        verifyNoInteractions(teamRepository, transferRepository);
    }


    @Test
    @DisplayName("선수 저장 과정에서 예외가 발생하면 이후 작업을 진행하지 않는다")
    void syncPlayerTransfers_playerSaveFailure() {

        // given
        TransferPlayerSyncData syncData =
                createPlayerSyncData(List.of(transferSyncData));

        DataIntegrityViolationException exception =
                new DataIntegrityViolationException(
                        "Player insert failed"
                );

        given(playerRepository.findByApiFootballId(PLAYER_API_ID))
                .willReturn(Optional.empty());

        given(playerRepository.save(any(Player.class)))
                .willThrow(exception);

        // when & then
        assertThatThrownBy(() ->
                transferSyncTxService.syncPlayerTransfers(syncData)
        ).isSameAs(exception);

        verifyNoInteractions(teamRepository, transferRepository);
    }


    @Test
    @DisplayName("영입 팀 저장이 실패하면 방출 팀 및 이적 기록을 처리하지 않는다")
    void syncPlayerTransfers_inTeamSaveFailure() {

        // given
        TransferPlayerSyncData syncData =
                createPlayerSyncData(List.of(transferSyncData));

        DataIntegrityViolationException exception =
                new DataIntegrityViolationException(
                        "In team insert failed"
                );

        mockExistingPlayer();

        given(teamRepository.findByApiFootballId(IN_TEAM_API_ID))
                .willReturn(Optional.empty());

        given(teamRepository.save(any(Team.class)))
                .willThrow(exception);

        // when & then
        assertThatThrownBy(() ->
                transferSyncTxService.syncPlayerTransfers(syncData)
        ).isSameAs(exception);

        verify(teamRepository, never())
                .findByApiFootballId(OUT_TEAM_API_ID);

        verifyNoInteractions(transferRepository);
    }


    @Test
    @DisplayName("방출 팀 저장이 실패하면 이적 기록을 처리하지 않는다")
    void syncPlayerTransfers_outTeamSaveFailure() {

        // given
        TransferPlayerSyncData syncData =
                createPlayerSyncData(List.of(transferSyncData));

        DataIntegrityViolationException exception =
                new DataIntegrityViolationException(
                        "Out team insert failed"
                );

        mockExistingPlayer();

        given(teamRepository.findByApiFootballId(IN_TEAM_API_ID))
                .willReturn(Optional.of(inTeam));

        given(teamRepository.findByApiFootballId(OUT_TEAM_API_ID))
                .willReturn(Optional.empty());

        given(teamRepository.save(any(Team.class)))
                .willThrow(exception);

        // when & then
        assertThatThrownBy(() ->
                transferSyncTxService.syncPlayerTransfers(syncData)
        ).isSameAs(exception);

        verifyNoInteractions(transferRepository);
    }


    @Test
    @DisplayName("이적 기록 저장이 실패하면 Repository 예외를 그대로 전달한다")
    void syncPlayerTransfers_transferSaveFailure() {

        // given
        TransferPlayerSyncData syncData =
                createPlayerSyncData(List.of(transferSyncData));

        DataIntegrityViolationException exception =
                new DataIntegrityViolationException(
                        "Transfer insert failed"
                );

        mockExistingPlayer();
        mockExistingTeams();

        given(transferRepository.findTransferWithTeams(
                IN_TEAM_ID,
                OUT_TEAM_ID,
                PLAYER_ID,
                TRANSFER_DATE
        )).willReturn(Optional.empty());

        given(transferRepository.save(any(Transfer.class)))
                .willThrow(exception);

        // when & then
        assertThatThrownBy(() ->
                transferSyncTxService.syncPlayerTransfers(syncData)
        ).isSameAs(exception);

        verify(transferRepository).save(any(Transfer.class));
    }


    @Test
    @DisplayName("두 번째 이적 기록 저장이 실패하면 이후 이적 기록을 처리하지 않는다")
    void syncPlayerTransfers_secondTransferFailure() {

        // given
        LocalDate secondDate = LocalDate.of(2024, 7, 1);
        LocalDate thirdDate = LocalDate.of(2022, 7, 1);

        PlayerTransferSyncData secondTransferData =
                createTransferSyncData(
                        secondDate,
                        "Free",
                        IN_TEAM_API_ID,
                        "Chelsea",
                        OUT_TEAM_API_ID,
                        "Arsenal"
                );

        PlayerTransferSyncData thirdTransferData =
                createTransferSyncData(
                        thirdDate,
                        "Loan",
                        IN_TEAM_API_ID,
                        "Chelsea",
                        OUT_TEAM_API_ID,
                        "Arsenal"
                );

        TransferPlayerSyncData syncData =
                createPlayerSyncData(List.of(
                        transferSyncData,
                        secondTransferData,
                        thirdTransferData
                ));

        DataIntegrityViolationException exception =
                new DataIntegrityViolationException(
                        "Second transfer insert failed"
                );

        mockExistingPlayer();
        mockExistingTeams();

        given(transferRepository.findTransferWithTeams(
                IN_TEAM_ID,
                OUT_TEAM_ID,
                PLAYER_ID,
                TRANSFER_DATE
        )).willReturn(Optional.empty());

        given(transferRepository.findTransferWithTeams(
                IN_TEAM_ID,
                OUT_TEAM_ID,
                PLAYER_ID,
                secondDate
        )).willReturn(Optional.empty());

        given(transferRepository.save(any(Transfer.class)))
                .willAnswer(invocation -> invocation.getArgument(0))
                .willThrow(exception);

        // when & then
        assertThatThrownBy(() ->
                transferSyncTxService.syncPlayerTransfers(syncData)
        ).isSameAs(exception);

        verify(transferRepository, times(2))
                .save(any(Transfer.class));

        verify(transferRepository, never())
                .findTransferWithTeams(
                        IN_TEAM_ID,
                        OUT_TEAM_ID,
                        PLAYER_ID,
                        thirdDate
                );
    }


    // ================================================
    // Mock Fixture
    // ================================================

    private void mockExistingPlayer() {

        given(playerRepository.findByApiFootballId(PLAYER_API_ID))
                .willReturn(Optional.of(player));
    }


    private void mockExistingTeams() {

        given(teamRepository.findByApiFootballId(IN_TEAM_API_ID))
                .willReturn(Optional.of(inTeam));

        given(teamRepository.findByApiFootballId(OUT_TEAM_API_ID))
                .willReturn(Optional.of(outTeam));
    }


    private void mockNewTeams() {

        given(teamRepository.findByApiFootballId(IN_TEAM_API_ID))
                .willReturn(Optional.empty());

        given(teamRepository.findByApiFootballId(OUT_TEAM_API_ID))
                .willReturn(Optional.empty());

        given(teamRepository.save(any(Team.class)))
                .willAnswer(invocation -> {

                    Team savedTeam = invocation.getArgument(0);

                    Long id = savedTeam.getApiFootballId()
                            .equals(IN_TEAM_API_ID)
                            ? IN_TEAM_ID
                            : OUT_TEAM_ID;

                    ReflectionTestUtils.setField(
                            savedTeam,
                            "id",
                            id
                    );

                    return savedTeam;
                });
    }


    private void mockNewTransfer(LocalDate date) {

        given(transferRepository.findTransferWithTeams(
                IN_TEAM_ID,
                OUT_TEAM_ID,
                PLAYER_ID,
                date
        )).willReturn(Optional.empty());

        given(transferRepository.save(any(Transfer.class)))
                .willAnswer(invocation -> invocation.getArgument(0));
    }


    // ================================================
    // Entity Fixture
    // ================================================

    private Player createPlayer(
            Long id,
            Long apiFootballId,
            String name
    ) {

        Player player = Player.createPlayer(
                name,
                apiFootballId
        );

        ReflectionTestUtils.setField(
                player,
                "id",
                id
        );

        return player;
    }


    private Team createTeam(
            Long id,
            Long apiFootballId,
            String name
    ) {

        Team team = Team.createTeam(
                name,
                apiFootballId
        );

        ReflectionTestUtils.setField(
                team,
                "id",
                id
        );

        return team;
    }


    private Transfer createTransfer(
            Long id,
            Player player,
            Team inTeam,
            Team outTeam,
            String type,
            LocalDate date
    ) {

        Transfer transfer = Transfer.createTransfer(
                player,
                inTeam,
                outTeam,
                type,
                date
        );

        ReflectionTestUtils.setField(
                transfer,
                "id",
                id
        );

        return transfer;
    }


    // ================================================
    // DTO Fixture
    // ================================================

    private TransferPlayerSyncData createPlayerSyncData(
            List<PlayerTransferSyncData> transfers
    ) {

        return new TransferPlayerSyncData(
                PLAYER_API_ID,
                "Saka",
                transfers
        );
    }


    private PlayerTransferSyncData createTransferSyncData(
            LocalDate date,
            String type,
            Long inTeamApiId,
            String inTeamName,
            Long outTeamApiId,
            String outTeamName
    ) {

        PlayerTransferTeamSyncData inTeamData =
                new PlayerTransferTeamSyncData(
                        inTeamApiId,
                        inTeamName,
                        "https://media.api-sports.io/football/teams/"
                                + inTeamApiId + ".png"
                );

        PlayerTransferTeamSyncData outTeamData =
                new PlayerTransferTeamSyncData(
                        outTeamApiId,
                        outTeamName,
                        "https://media.api-sports.io/football/teams/"
                                + outTeamApiId + ".png"
                );

        return new PlayerTransferSyncData(
                date,
                type,
                inTeamData,
                outTeamData
        );
    }
}