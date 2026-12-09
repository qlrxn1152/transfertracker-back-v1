package com.dhoon.transfertracker.internal.transfer.sync.service.impl;

import com.dhoon.transfertracker.TransferTrackerApplication;
import com.dhoon.transfertracker.internal.player.domain.Player;
import com.dhoon.transfertracker.internal.player.repository.PlayerRepository;
import com.dhoon.transfertracker.internal.sync.transfer.dto.record.*;
import com.dhoon.transfertracker.internal.sync.transfer.service.impl.TransferSyncTxService;
import com.dhoon.transfertracker.internal.team.domain.Team;
import com.dhoon.transfertracker.internal.team.repository.TeamRepository;
import com.dhoon.transfertracker.internal.transfer.domain.Transfer;
import com.dhoon.transfertracker.internal.transfer.repository.TransferRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.mysql.MySQLContainer;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.*;

@DataJpaTest
@Testcontainers
@ActiveProfiles("test")
@ContextConfiguration(classes = TransferTrackerApplication.class)
@AutoConfigureTestDatabase(
        replace = AutoConfigureTestDatabase.Replace.NONE
)
@Import(TransferSyncTxService.class)
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class TransferSyncTxServiceIntegrationTest {

    private static final Long PLAYER_API_ID = 990001L;

    private static final Long IN_TEAM_API_ID = 990011L;
    private static final Long OUT_TEAM_API_ID = 990012L;
    private static final Long THIRD_TEAM_API_ID = 990013L;

    private static final LocalDate TRANSFER_DATE =
            LocalDate.of(2026, 7, 1);

    @Container
    static MySQLContainer mysql =
            new MySQLContainer("mysql:8.4");


    @DynamicPropertySource
    static void configureProperties(
            DynamicPropertyRegistry registry
    ) {
        registry.add(
                "spring.datasource.url",
                mysql::getJdbcUrl
        );

        registry.add(
                "spring.datasource.username",
                mysql::getUsername
        );

        registry.add(
                "spring.datasource.password",
                mysql::getPassword
        );
    }


    @Autowired
    private TransferSyncTxService txService;

    @Autowired
    private PlayerRepository playerRepository;

    @Autowired
    private TeamRepository teamRepository;

    @Autowired
    private TransferRepository transferRepository;


    // ================================================
    // 테스트 데이터 정리
    // ================================================

    @AfterEach
    void cleanUp() {

        playerRepository.findByApiFootballId(PLAYER_API_ID)
                .ifPresent(player -> {

                    List<Transfer> transfers =
                            transferRepository
                                    .findPlayerTransfersWithDetail(
                                            player.getId()
                                    );

                    transferRepository.deleteAll(transfers);

                    playerRepository.delete(player);
                });

        List<Long> teamApiIds = List.of(
                IN_TEAM_API_ID,
                OUT_TEAM_API_ID,
                THIRD_TEAM_API_ID
        );

        for (Long teamApiId : teamApiIds) {

            teamRepository.findByApiFootballId(teamApiId)
                    .ifPresent(teamRepository::delete);
        }
    }


    // ================================================
    // 신규 데이터 저장
    // ================================================

    @Test
    @DisplayName("신규 선수의 이적 기록이 없으면 선수만 저장한다")
    void syncPlayerTransfers_newPlayerEmptyTransfers() {

        // given
        long teamCountBefore = teamRepository.count();
        long transferCountBefore = transferRepository.count();

        TransferPlayerSyncData syncData =
                createPlayerSyncData(List.of());

        // when
        PlayerTransfers response =
                txService.syncPlayerTransfers(syncData);

        // then
        Player savedPlayer = playerRepository.findByApiFootballId(PLAYER_API_ID)
                        .orElseThrow();

        assertThat(savedPlayer.getId()).isNotNull();

        assertThat(savedPlayer.getApiFootballId())
                .isEqualTo(PLAYER_API_ID);

        assertThat(savedPlayer.getDisplayName())
                .isEqualTo("Test Player");

        assertThat(response.playerId())
                .isEqualTo(savedPlayer.getId());

        assertThat(response.playerTransfers()).isEmpty();

        assertThat(teamRepository.count())
                .isEqualTo(teamCountBefore);

        assertThat(transferRepository.count())
                .isEqualTo(transferCountBefore);
    }


    @Test
    @DisplayName("신규 선수와 팀, 이적 기록을 실제 DB에 저장한다")
    void syncPlayerTransfers_allNew() {

        // given
        long playerCountBefore = playerRepository.count();
        long teamCountBefore = teamRepository.count();
        long transferCountBefore = transferRepository.count();

        TransferPlayerSyncData syncData =
                createPlayerSyncData(
                        List.of(createDefaultTransfer())
                );

        // when
        PlayerTransfers response =
                txService.syncPlayerTransfers(syncData);

        // then
        Player savedPlayer = findPlayer();

        Team savedInTeam = findTeam(IN_TEAM_API_ID);

        Team savedOutTeam = findTeam(OUT_TEAM_API_ID);

        Transfer savedTransfer =
                transferRepository.findTransferWithTeams(
                        savedInTeam.getId(),
                        savedOutTeam.getId(),
                        savedPlayer.getId(),
                        TRANSFER_DATE
                ).orElseThrow();

        assertThat(savedTransfer.getId()).isNotNull();

        assertThat(savedTransfer.getPlayer().getId())
                .isEqualTo(savedPlayer.getId());

        assertThat(savedTransfer.getInTeam().getId())
                .isEqualTo(savedInTeam.getId());

        assertThat(savedTransfer.getOutTeam().getId())
                .isEqualTo(savedOutTeam.getId());

        assertThat(savedTransfer.getTransferDate())
                .isEqualTo(TRANSFER_DATE);

        assertThat(savedTransfer.getTransferType())
                .isEqualTo("Loan");

        assertThat(response.playerId())
                .isEqualTo(savedPlayer.getId());

        assertThat(response.playerTransfers())
                .containsExactly(
                        PlayerTransferItem.create(savedTransfer)
                );

        assertThat(playerRepository.count())
                .isEqualTo(playerCountBefore + 1);

        assertThat(teamRepository.count())
                .isEqualTo(teamCountBefore + 2);

        assertThat(transferRepository.count())
                .isEqualTo(transferCountBefore + 1);
    }


    // ================================================
    // 중복 저장 방지
    // ================================================

    @Test
    @DisplayName("동일한 선수의 이적 정보를 반복 동기화해도 중복 저장하지 않는다")
    void syncPlayerTransfers_repeatedSync() {

        // given
        TransferPlayerSyncData syncData =
                createPlayerSyncData(
                        List.of(createDefaultTransfer())
                );

        // when
        PlayerTransfers firstResponse =
                txService.syncPlayerTransfers(syncData);

        Player player = findPlayer();
        Team inTeam = findTeam(IN_TEAM_API_ID);
        Team outTeam = findTeam(OUT_TEAM_API_ID);

        Transfer firstTransfer =
                transferRepository.findTransferWithTeams(
                        inTeam.getId(),
                        outTeam.getId(),
                        player.getId(),
                        TRANSFER_DATE
                ).orElseThrow();

        Long originalTransferId = firstTransfer.getId();

        long playerCount = playerRepository.count();
        long teamCount = teamRepository.count();
        long transferCount = transferRepository.count();

        PlayerTransfers secondResponse =
                txService.syncPlayerTransfers(syncData);

        // then
        Transfer secondTransfer =
                transferRepository.findTransferWithTeams(
                        inTeam.getId(),
                        outTeam.getId(),
                        player.getId(),
                        TRANSFER_DATE
                ).orElseThrow();

        assertThat(secondTransfer.getId())
                .isEqualTo(originalTransferId);

        assertThat(secondResponse)
                .isEqualTo(firstResponse);

        assertThat(playerRepository.count())
                .isEqualTo(playerCount);

        assertThat(teamRepository.count())
                .isEqualTo(teamCount);

        assertThat(transferRepository.count())
                .isEqualTo(transferCount);
    }


    @Test
    @DisplayName("기존 이적 유형과 다른 응답이 들어와도 기존 이적 기록을 유지한다")
    void syncPlayerTransfers_preserveTransferType() {

        // given
        txService.syncPlayerTransfers(
                createPlayerSyncData(
                        List.of(createDefaultTransfer())
                )
        );

        PlayerTransferSyncData changedTransfer =
                createTransfer(
                        TRANSFER_DATE,
                        "Free",
                        IN_TEAM_API_ID,
                        "Chelsea",
                        OUT_TEAM_API_ID,
                        "Arsenal"
                );

        long transferCount = transferRepository.count();

        // when
        PlayerTransfers response =
                txService.syncPlayerTransfers(
                        createPlayerSyncData(
                                List.of(changedTransfer)
                        )
                );

        // then
        Player player = findPlayer();

        Team inTeam = findTeam(IN_TEAM_API_ID);
        Team outTeam = findTeam(OUT_TEAM_API_ID);

        Transfer savedTransfer =
                transferRepository.findTransferWithTeams(
                        inTeam.getId(),
                        outTeam.getId(),
                        player.getId(),
                        TRANSFER_DATE
                ).orElseThrow();

        assertThat(savedTransfer.getTransferType())
                .isEqualTo("Loan");

        assertThat(response.playerTransfers()
                .getFirst()
                .transferType())
                .isEqualTo("Loan");

        assertThat(transferRepository.count())
                .isEqualTo(transferCount);
    }


    @Test
    @DisplayName("하나의 응답에 동일한 이적 기록이 반복되어도 DB에는 한 건만 저장한다")
    void syncPlayerTransfers_duplicateItems() {

        // given
        PlayerTransferSyncData transfer =
                createDefaultTransfer();

        long transferCountBefore = transferRepository.count();

        TransferPlayerSyncData syncData =
                createPlayerSyncData(
                        List.of(transfer, transfer)
                );

        // when
        PlayerTransfers response =
                txService.syncPlayerTransfers(syncData);

        // then
        Player player = findPlayer();

        assertThat(
                transferRepository.findPlayerTransfersWithDetail(
                        player.getId()
                )
        ).hasSize(1);

        assertThat(transferRepository.count())
                .isEqualTo(transferCountBefore + 1);

        assertThat(response.playerTransfers()).hasSize(2);

        assertThat(response.playerTransfers().get(0))
                .isEqualTo(response.playerTransfers().get(1));
    }


    // ================================================
    // 복수 이적 기록
    // ================================================

    @Test
    @DisplayName("여러 이적 기록에서 동일한 팀을 재사용한다")
    void syncPlayerTransfers_multipleTransfers() {

        // given
        long playerCountBefore = playerRepository.count();
        long teamCountBefore = teamRepository.count();
        long transferCountBefore = transferRepository.count();

        PlayerTransferSyncData firstTransfer =
                createDefaultTransfer();

        PlayerTransferSyncData secondTransfer =
                createTransfer(
                        LocalDate.of(2024, 7, 1),
                        "Free",
                        OUT_TEAM_API_ID,
                        "Arsenal",
                        THIRD_TEAM_API_ID,
                        "Liverpool"
                );

        TransferPlayerSyncData syncData =
                createPlayerSyncData(
                        List.of(
                                firstTransfer,
                                secondTransfer
                        )
                );

        // when
        PlayerTransfers response =
                txService.syncPlayerTransfers(syncData);

        // then
        Player player = findPlayer();

        List<Transfer> savedTransfers =
                transferRepository.findPlayerTransfersWithDetail(
                        player.getId()
                );

        assertThat(savedTransfers).hasSize(2);

        assertThat(savedTransfers)
                .extracting(Transfer::getTransferDate)
                .containsExactly(
                        TRANSFER_DATE,
                        LocalDate.of(2024, 7, 1)
                );

        assertThat(playerRepository.count())
                .isEqualTo(playerCountBefore + 1);

        assertThat(teamRepository.count())
                .isEqualTo(teamCountBefore + 3);

        assertThat(transferRepository.count())
                .isEqualTo(transferCountBefore + 2);

        assertThat(response.playerTransfers()).hasSize(2);

        assertThat(response.playerTransfers().get(0).outTeamId())
                .isEqualTo(
                        response.playerTransfers().get(1).inTeamId()
                );
    }


    @Test
    @DisplayName("기존 이적 기록과 신규 이적 기록이 혼합되면 신규 기록만 추가한다")
    void syncPlayerTransfers_existingAndNewTransfers() {

        // given
        PlayerTransferSyncData firstTransfer =
                createDefaultTransfer();

        txService.syncPlayerTransfers(
                createPlayerSyncData(List.of(firstTransfer))
        );

        long playerCount = playerRepository.count();
        long teamCount = teamRepository.count();
        long transferCount = transferRepository.count();

        PlayerTransferSyncData secondTransfer =
                createTransfer(
                        LocalDate.of(2024, 7, 1),
                        "Free",
                        OUT_TEAM_API_ID,
                        "Arsenal",
                        THIRD_TEAM_API_ID,
                        "Liverpool"
                );

        // when
        PlayerTransfers response =
                txService.syncPlayerTransfers(
                        createPlayerSyncData(
                                List.of(
                                        firstTransfer,
                                        secondTransfer
                                )
                        )
                );

        // then
        assertThat(playerRepository.count())
                .isEqualTo(playerCount);

        assertThat(teamRepository.count())
                .isEqualTo(teamCount + 1);

        assertThat(transferRepository.count())
                .isEqualTo(transferCount + 1);

        assertThat(response.playerTransfers()).hasSize(2);
    }


    // ================================================
    // 기존 엔티티 유지
    // ================================================

    @Test
    @DisplayName("기존 선수와 팀의 한글 이름을 유지한다")
    void syncPlayerTransfers_preserveKoreanNames() {

        // given
        Player player =
                Player.createPlayer(
                        "Test Player",
                        PLAYER_API_ID
                );

        player.assignKoPlayerName("테스트 선수");

        playerRepository.save(player);

        Team inTeam =
                Team.createTeam(
                        "Chelsea",
                        IN_TEAM_API_ID
                );

        inTeam.assignKoTeamName("첼시");

        teamRepository.save(inTeam);

        Team outTeam =
                Team.createTeam(
                        "Arsenal",
                        OUT_TEAM_API_ID
                );

        outTeam.assignKoTeamName("아스널");

        teamRepository.save(outTeam);

        // when
        PlayerTransfers response =
                txService.syncPlayerTransfers(
                        createPlayerSyncData(
                                List.of(createDefaultTransfer())
                        )
                );

        // then
        assertThat(response.playerName())
                .isEqualTo("테스트 선수");

        assertThat(response.playerTransfers()
                .getFirst()
                .inTeamName())
                .isEqualTo("첼시");

        assertThat(response.playerTransfers()
                .getFirst()
                .outTeamName())
                .isEqualTo("아스널");

        assertThat(findPlayer().getDisplayName())
                .isEqualTo("테스트 선수");

        assertThat(findTeam(IN_TEAM_API_ID).getDisplayName())
                .isEqualTo("첼시");

        assertThat(findTeam(OUT_TEAM_API_ID).getDisplayName())
                .isEqualTo("아스널");
    }


    // ================================================
    // Transaction Rollback
    // ================================================

    @Test
    @DisplayName("두 번째 이적 기록 처리 실패 시 신규 선수, 팀, 이적 기록을 모두 롤백한다")
    void syncPlayerTransfers_rollbackAll() {

        // given
        long playerCountBefore = playerRepository.count();
        long teamCountBefore = teamRepository.count();
        long transferCountBefore = transferRepository.count();

        PlayerTransferSyncData validTransfer =
                createDefaultTransfer();

        PlayerTransferSyncData invalidTransfer =
                createTransfer(
                        LocalDate.of(2024, 7, 1),
                        "Free",
                        THIRD_TEAM_API_ID,
                        "Liverpool",
                        THIRD_TEAM_API_ID,
                        "Liverpool"
                );

        TransferPlayerSyncData syncData =
                createPlayerSyncData(
                        List.of(
                                validTransfer,
                                invalidTransfer
                        )
                );

        // when
        assertThatThrownBy(() -> txService.syncPlayerTransfers(syncData))
                .isInstanceOf(RuntimeException.class);

        // then
        assertThat(
                playerRepository.findByApiFootballId(
                        PLAYER_API_ID
                )
        ).isEmpty();

        assertThat(
                teamRepository.findByApiFootballId(
                        IN_TEAM_API_ID
                )
        ).isEmpty();

        assertThat(
                teamRepository.findByApiFootballId(
                        OUT_TEAM_API_ID
                )
        ).isEmpty();

        assertThat(
                teamRepository.findByApiFootballId(
                        THIRD_TEAM_API_ID
                )
        ).isEmpty();

        assertThat(playerRepository.count())
                .isEqualTo(playerCountBefore);

        assertThat(teamRepository.count())
                .isEqualTo(teamCountBefore);

        assertThat(transferRepository.count())
                .isEqualTo(transferCountBefore);
    }


    @Test
    @DisplayName("동기화 실패 시 기존에 저장되어 있던 데이터는 유지한다")
    void syncPlayerTransfers_rollbackOnlyNewData() {

        // given
        txService.syncPlayerTransfers(
                createPlayerSyncData(
                        List.of(createDefaultTransfer())
                )
        );

        Player existingPlayer = findPlayer();

        Team existingInTeam =
                findTeam(IN_TEAM_API_ID);

        Team existingOutTeam =
                findTeam(OUT_TEAM_API_ID);

        Transfer existingTransfer =
                transferRepository.findTransferWithTeams(
                        existingInTeam.getId(),
                        existingOutTeam.getId(),
                        existingPlayer.getId(),
                        TRANSFER_DATE
                ).orElseThrow();

        Long originalTransferId = existingTransfer.getId();

        long playerCount = playerRepository.count();
        long teamCount = teamRepository.count();
        long transferCount = transferRepository.count();

        PlayerTransferSyncData validNewTransfer =
                createTransfer(
                        LocalDate.of(2024, 7, 1),
                        "Free",
                        OUT_TEAM_API_ID,
                        "Arsenal",
                        THIRD_TEAM_API_ID,
                        "Liverpool"
                );

        PlayerTransferSyncData invalidTransfer =
                createTransfer(
                        LocalDate.of(2022, 7, 1),
                        "Loan",
                        THIRD_TEAM_API_ID,
                        "Liverpool",
                        THIRD_TEAM_API_ID,
                        "Liverpool"
                );

        TransferPlayerSyncData syncData =
                createPlayerSyncData(
                        List.of(
                                validNewTransfer,
                                invalidTransfer
                        )
                );

        // when
        assertThatThrownBy(() ->
                txService.syncPlayerTransfers(syncData)
        ).isInstanceOf(RuntimeException.class);

        // then
        assertThat(playerRepository.count())
                .isEqualTo(playerCount);

        assertThat(teamRepository.count())
                .isEqualTo(teamCount);

        assertThat(transferRepository.count())
                .isEqualTo(transferCount);

        assertThat(findPlayer().getId())
                .isEqualTo(existingPlayer.getId());

        assertThat(
                teamRepository.findByApiFootballId(
                        THIRD_TEAM_API_ID
                )
        ).isEmpty();

        List<Transfer> savedTransfers =
                transferRepository.findPlayerTransfersWithDetail(
                        existingPlayer.getId()
                );

        assertThat(savedTransfers).hasSize(1);

        assertThat(savedTransfers.getFirst().getId())
                .isEqualTo(originalTransferId);
    }


    // ================================================
    // Test Fixture
    // ================================================

    private Player findPlayer() {

        return playerRepository
                .findByApiFootballId(PLAYER_API_ID)
                .orElseThrow();
    }


    private Team findTeam(Long teamApiId) {

        return teamRepository
                .findByApiFootballId(teamApiId)
                .orElseThrow();
    }


    private TransferPlayerSyncData createPlayerSyncData(
            List<PlayerTransferSyncData> transfers
    ) {

        return new TransferPlayerSyncData(
                PLAYER_API_ID,
                "Test Player",
                transfers
        );
    }


    private PlayerTransferSyncData createDefaultTransfer() {

        return createTransfer(
                TRANSFER_DATE,
                "Loan",
                IN_TEAM_API_ID,
                "Chelsea",
                OUT_TEAM_API_ID,
                "Arsenal"
        );
    }


    private PlayerTransferSyncData createTransfer(
            LocalDate date,
            String type,
            Long inTeamApiId,
            String inTeamName,
            Long outTeamApiId,
            String outTeamName
    ) {

        PlayerTransferTeamSyncData inTeamData =
                createTeamSyncData(
                        inTeamApiId,
                        inTeamName
                );

        PlayerTransferTeamSyncData outTeamData =
                createTeamSyncData(
                        outTeamApiId,
                        outTeamName
                );

        return new PlayerTransferSyncData(
                date,
                type,
                inTeamData,
                outTeamData
        );
    }


    private PlayerTransferTeamSyncData createTeamSyncData(
            Long teamApiId,
            String teamName
    ) {

        return new PlayerTransferTeamSyncData(
                teamApiId,
                teamName,
                "https://media.api-sports.io/football/teams/"
                        + teamApiId + ".png"
        );
    }
}