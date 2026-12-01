package com.dhoon.transfertracker.internal.transfer.repository;

import com.dhoon.transfertracker.TransferTrackerApplication;
import com.dhoon.transfertracker.internal.player.domain.Player;
import com.dhoon.transfertracker.internal.team.domain.Team;
import com.dhoon.transfertracker.internal.transfer.domain.Transfer;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.PersistenceContext;
import org.hibernate.Hibernate;
import org.hibernate.SessionFactory;
import org.hibernate.exception.ConstraintViolationException;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.mysql.MySQLContainer;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;

@DataJpaTest
@Testcontainers
@ActiveProfiles("test")
@ContextConfiguration(classes = TransferTrackerApplication.class)
@AutoConfigureTestDatabase(
        replace = AutoConfigureTestDatabase.Replace.NONE
)
class TransferRepositoryTest {

    @Container
    static MySQLContainer mysql =
            new MySQLContainer("mysql:8.4");

    @DynamicPropertySource
    static void configureProperties(
            DynamicPropertyRegistry registry
    ) {
        registry.add("spring.datasource.url", mysql::getJdbcUrl);
        registry.add("spring.datasource.username", mysql::getUsername);
        registry.add("spring.datasource.password", mysql::getPassword);
    }

    @Autowired
    private TransferRepository transferRepository;

    @Autowired
    private EntityManagerFactory entityManagerFactory;

    @PersistenceContext
    private EntityManager em;

    private static final LocalDate TRANSFER_DATE =
            LocalDate.of(2026, 7, 1);


    // ================================================
    // findByIdWithDetail
    // ================================================

    @Test
    @DisplayName("이적 ID로 선수 및 영입 팀과 방출 팀 정보를 조회한다")
    void findByIdWithDetail_success() {

        // given
        Player player = persistPlayer("Saka", 100L);
        Team inTeam = persistTeam("Chelsea", 49L);
        Team outTeam = persistTeam("Arsenal", 42L);

        Transfer transfer = persistTransfer(
                player,
                inTeam,
                outTeam,
                "Loan",
                TRANSFER_DATE
        );

        Long transferId = transfer.getId();

        flushAndClear();

        // when
        Optional<Transfer> result = transferRepository.findByIdWithDetail(transferId);

        // then
        assertThat(result).isPresent();

        Transfer response = result.orElseThrow();

        assertThat(response.getId())
                .isEqualTo(transferId);

        assertThat(response.getPlayer().getId())
                .isEqualTo(player.getId());

        assertThat(response.getPlayer().getDisplayName())
                .isEqualTo("Saka");

        assertThat(response.getInTeam().getId())
                .isEqualTo(inTeam.getId());

        assertThat(response.getInTeam().getDisplayName())
                .isEqualTo("Chelsea");

        assertThat(response.getOutTeam().getId())
                .isEqualTo(outTeam.getId());

        assertThat(response.getOutTeam().getDisplayName())
                .isEqualTo("Arsenal");

        assertThat(response.getTransferType())
                .isEqualTo("Loan");

        assertThat(response.getTransferDate())
                .isEqualTo(TRANSFER_DATE);
    }


    @Test
    @DisplayName("존재하지 않는 이적 ID로 조회하면 빈 Optional을 반환한다")
    void findByIdWithDetail_notFound() {

        // when
        Optional<Transfer> result = transferRepository.findByIdWithDetail(Long.MAX_VALUE);

        // then
        assertThat(result).isEmpty();
    }


    @Test
    @DisplayName("이적 상세 조회 시 Player와 두 Team을 하나의 SQL로 조회한다")
    void findByIdWithDetail_fetchJoin() {

        // given
        Player player = persistPlayer("Saka", 100L);
        Team inTeam = persistTeam("Chelsea", 49L);
        Team outTeam = persistTeam("Arsenal", 42L);

        Transfer transfer = persistTransfer(
                player,
                inTeam,
                outTeam,
                "Loan",
                TRANSFER_DATE
        );

        Long transferId = transfer.getId();

        flushAndClear();

        Statistics statistics = getStatistics();
        boolean previouslyEnabled =
                statistics.isStatisticsEnabled();

        statistics.setStatisticsEnabled(true);
        statistics.clear();

        try {
            // when
            Transfer result = transferRepository.findByIdWithDetail(transferId)
                    .orElseThrow();

            // then
            assertThat(statistics.getPrepareStatementCount())
                    .isEqualTo(1L);

            assertThat(Hibernate.isInitialized(result.getPlayer()))
                    .isTrue();

            assertThat(Hibernate.isInitialized(result.getInTeam()))
                    .isTrue();

            assertThat(Hibernate.isInitialized(result.getOutTeam()))
                    .isTrue();

            assertThat(result.getPlayer().getDisplayName())
                    .isEqualTo("Saka");

            assertThat(result.getInTeam().getDisplayName())
                    .isEqualTo("Chelsea");

            assertThat(result.getOutTeam().getDisplayName())
                    .isEqualTo("Arsenal");

            assertThat(statistics.getPrepareStatementCount())
                    .isEqualTo(1L);

        } finally {
            statistics.clear();
            statistics.setStatisticsEnabled(previouslyEnabled);
        }
    }


    // ================================================
    // findPlayerTransfersWithDetail
    // ================================================

    @Test
    @DisplayName("특정 선수의 이적 이력만 조회한다")
    void findPlayerTransfersWithDetail_success() {

        // given
        Player player1 = persistPlayer("Saka", 100L);
        Player player2 = persistPlayer("Rice", 200L);

        Team arsenal = persistTeam("Arsenal", 42L);
        Team chelsea = persistTeam("Chelsea", 49L);
        Team westHam = persistTeam("West Ham", 48L);

        Transfer transfer1 = persistTransfer(
                player1,
                arsenal,
                westHam,
                "Free",
                LocalDate.of(2024, 7, 1)
        );

        Transfer transfer2 = persistTransfer(
                player1,
                chelsea,
                arsenal,
                "Loan",
                LocalDate.of(2026, 7, 1)
        );

        Transfer otherTransfer = persistTransfer(
                player2,
                arsenal,
                westHam,
                "€ 100M",
                LocalDate.of(2025, 7, 1)
        );

        Long playerId = player1.getId();

        flushAndClear();

        // when
        List<Transfer> result = transferRepository.findPlayerTransfersWithDetail(playerId);

        // then
        assertThat(result).hasSize(2);

        assertThat(result)
                .extracting(Transfer::getId)
                .containsExactly(
                        transfer2.getId(),
                        transfer1.getId()
                );

        assertThat(result)
                .extracting(Transfer::getId)
                .doesNotContain(otherTransfer.getId());

        assertThat(result).allSatisfy(transfer ->
                assertThat(transfer.getPlayer().getId())
                        .isEqualTo(playerId)
        );
    }


    @Test
    @DisplayName("이적 이력이 없는 선수는 빈 리스트를 반환한다")
    void findPlayerTransfersWithDetail_empty() {

        // given
        Player player1 = persistPlayer("Saka", 100L);
        Player player2 = persistPlayer("Rice", 200L);

        Team arsenal = persistTeam("Arsenal", 42L);
        Team chelsea = persistTeam("Chelsea", 49L);

        persistTransfer(
                player2,
                chelsea,
                arsenal,
                "Loan",
                TRANSFER_DATE
        );

        Long playerId = player1.getId();

        flushAndClear();

        // when
        List<Transfer> result = transferRepository.findPlayerTransfersWithDetail(playerId);

        // then
        assertThat(result).isEmpty();
    }


    @Test
    @DisplayName("존재하지 않는 선수 ID로 조회하면 빈 리스트를 반환한다")
    void findPlayerTransfersWithDetail_notFound() {

        // when
        List<Transfer> result = transferRepository.findPlayerTransfersWithDetail(Long.MAX_VALUE);

        // then
        assertThat(result).isEmpty();
    }


    @Test
    @DisplayName("선수의 이적 이력을 이적 날짜 내림차순으로 정렬한다(최신순)")
    void findPlayerTransfersWithDetail_orderByTransferDate() {

        // given
        Player player = persistPlayer("Saka", 100L);

        Team arsenal = persistTeam("Arsenal", 42L);
        Team chelsea = persistTeam("Chelsea", 49L);

        LocalDate oldest = LocalDate.of(2023, 7, 1);
        LocalDate middle = LocalDate.of(2024, 7, 1);
        LocalDate latest = LocalDate.of(2025, 7, 1);

        // 저장 순서와 조회 정렬 순서를 다르게 설정
        persistTransfer(
                player, chelsea, arsenal, "Loan", middle
        );

        persistTransfer(
                player, chelsea, arsenal, "Loan", oldest
        );

        persistTransfer(
                player, chelsea, arsenal, "Loan", latest
        );

        Long playerId = player.getId();

        flushAndClear();

        // when
        List<Transfer> result = transferRepository.findPlayerTransfersWithDetail(playerId);

        // then
        assertThat(result)
                .extracting(Transfer::getTransferDate)
                .containsExactly(latest, middle, oldest);
    }


    @Test
    @DisplayName("이적 날짜가 동일하면 Transfer ID 내림차순으로 정렬한다")
    void findPlayerTransfersWithDetail_orderByTransferId() {

        // given
        Player player = persistPlayer("Saka", 100L);

        Team arsenal = persistTeam("Arsenal", 42L);
        Team chelsea = persistTeam("Chelsea", 49L);
        Team liverpool = persistTeam("Liverpool", 40L);
        Team everton = persistTeam("Everton", 45L);

        Transfer transfer1 = persistTransfer(
                player,
                chelsea,
                arsenal,
                "Loan",
                TRANSFER_DATE
        );

        Transfer transfer2 = persistTransfer(
                player,
                liverpool,
                chelsea,
                "Loan",
                TRANSFER_DATE
        );

        Transfer transfer3 = persistTransfer(
                player,
                everton,
                liverpool,
                "Loan",
                TRANSFER_DATE
        );

        Long playerId = player.getId();

        flushAndClear();

        // when
        List<Transfer> result = transferRepository.findPlayerTransfersWithDetail(playerId);

        // then
        assertThat(result)
                .extracting(Transfer::getId)
                .containsExactly(
                        transfer3.getId(),
                        transfer2.getId(),
                        transfer1.getId()
                );
    }


    @Test
    @DisplayName("여러 이적 이력을 조회해도 연관관계 접근 시 추가 SQL이 발생하지 않는다")
    void findPlayerTransfersWithDetail_fetchJoin() {

        // given
        Player player = persistPlayer("Saka", 100L);

        Team arsenal = persistTeam("Arsenal", 42L);
        Team chelsea = persistTeam("Chelsea", 49L);
        Team liverpool = persistTeam("Liverpool", 40L);

        persistTransfer(
                player,
                chelsea,
                arsenal,
                "Loan",
                LocalDate.of(2025, 7, 1)
        );

        persistTransfer(
                player,
                liverpool,
                chelsea,
                "Free",
                LocalDate.of(2026, 7, 1)
        );

        Long playerId = player.getId();

        flushAndClear();

        Statistics statistics = getStatistics();
        boolean previouslyEnabled =
                statistics.isStatisticsEnabled();

        statistics.setStatisticsEnabled(true);
        statistics.clear();

        try {
            // when
            List<Transfer> result = transferRepository.findPlayerTransfersWithDetail(playerId);

            // then
            assertThat(result).hasSize(2);

            assertThat(statistics.getPrepareStatementCount())
                    .isEqualTo(1L);

            assertThat(result).allSatisfy(transfer -> {

                assertThat(Hibernate.isInitialized(
                        transfer.getPlayer()
                )).isTrue();

                assertThat(Hibernate.isInitialized(
                        transfer.getInTeam()
                )).isTrue();

                assertThat(Hibernate.isInitialized(
                        transfer.getOutTeam()
                )).isTrue();

                assertThat(transfer.getPlayer().getDisplayName())
                        .isEqualTo("Saka");
            });

            assertThat(result)
                    .extracting(t -> t.getInTeam().getDisplayName())
                    .containsExactly("Liverpool", "Chelsea");

            assertThat(result)
                    .extracting(t -> t.getOutTeam().getDisplayName())
                    .containsExactly("Chelsea", "Arsenal");

            assertThat(statistics.getPrepareStatementCount())
                    .isEqualTo(1L);

        } finally {
            statistics.clear();
            statistics.setStatisticsEnabled(previouslyEnabled);
        }
    }


    // ================================================
    // findTransferWithTeams
    // ================================================

    @Test
    @DisplayName("선수와 영입 팀, 방출 팀, 이적 날짜가 일치하는 이적 정보를 조회한다")
    void findTransferWithTeams_success() {

        // given
        Player player = persistPlayer("Saka", 100L);

        Team inTeam = persistTeam("Chelsea", 49L);
        Team outTeam = persistTeam("Arsenal", 42L);

        Transfer transfer = persistTransfer(
                player,
                inTeam,
                outTeam,
                "Loan",
                TRANSFER_DATE
        );

        Long transferId = transfer.getId();
        Long playerId = player.getId();
        Long inTeamId = inTeam.getId();
        Long outTeamId = outTeam.getId();

        flushAndClear();

        // when
        Optional<Transfer> result =
                transferRepository.findTransferWithTeams(
                        inTeamId,
                        outTeamId,
                        playerId,
                        TRANSFER_DATE
                );

        // then
        assertThat(result).isPresent();

        Transfer response = result.orElseThrow();

        assertThat(response.getId())
                .isEqualTo(transferId);

        assertThat(response.getPlayer().getId())
                .isEqualTo(playerId);

        assertThat(response.getInTeam().getId())
                .isEqualTo(inTeamId);

        assertThat(response.getOutTeam().getId())
                .isEqualTo(outTeamId);

        assertThat(response.getInTeam().getDisplayName())
                .isEqualTo("Chelsea");

        assertThat(response.getOutTeam().getDisplayName())
                .isEqualTo("Arsenal");

        assertThat(response.getTransferDate())
                .isEqualTo(TRANSFER_DATE);
    }


    @Test
    @DisplayName("영입 팀이 다르면 빈 Optional을 반환한다")
    void findTransferWithTeams_differentInTeam() {

        // given
        Player player = persistPlayer("Saka", 100L);

        Team arsenal = persistTeam("Arsenal", 42L);
        Team chelsea = persistTeam("Chelsea", 49L);
        Team liverpool = persistTeam("Liverpool", 40L);

        persistTransfer(
                player,
                chelsea,
                arsenal,
                "Loan",
                TRANSFER_DATE
        );

        flushAndClear();

        // when
        Optional<Transfer> result =
                transferRepository.findTransferWithTeams(
                        liverpool.getId(),
                        arsenal.getId(),
                        player.getId(),
                        TRANSFER_DATE
                );

        // then
        assertThat(result).isEmpty();
    }


    @Test
    @DisplayName("방출 팀이 다르면 빈 Optional을 반환한다")
    void findTransferWithTeams_differentOutTeam() {

        // given
        Player player = persistPlayer("Saka", 100L);

        Team arsenal = persistTeam("Arsenal", 42L);
        Team chelsea = persistTeam("Chelsea", 49L);
        Team liverpool = persistTeam("Liverpool", 40L);

        persistTransfer(
                player,
                chelsea,
                arsenal,
                "Loan",
                TRANSFER_DATE
        );

        flushAndClear();

        // when
        Optional<Transfer> result =
                transferRepository.findTransferWithTeams(
                        chelsea.getId(),
                        liverpool.getId(),
                        player.getId(),
                        TRANSFER_DATE
                );

        // then
        assertThat(result).isEmpty();
    }


    @Test
    @DisplayName("선수가 다르면 빈 Optional을 반환한다")
    void findTransferWithTeams_differentPlayer() {

        // given
        Player player1 = persistPlayer("Saka", 100L);
        Player player2 = persistPlayer("Rice", 200L);

        Team arsenal = persistTeam("Arsenal", 42L);
        Team chelsea = persistTeam("Chelsea", 49L);

        persistTransfer(
                player1,
                chelsea,
                arsenal,
                "Loan",
                TRANSFER_DATE
        );

        flushAndClear();

        // when
        Optional<Transfer> result =
                transferRepository.findTransferWithTeams(
                        chelsea.getId(),
                        arsenal.getId(),
                        player2.getId(),
                        TRANSFER_DATE
                );

        // then
        assertThat(result).isEmpty();
    }


    @Test
    @DisplayName("이적 날짜가 다르면 빈 Optional을 반환한다")
    void findTransferWithTeams_differentTransferDate() {

        // given
        Player player = persistPlayer("Saka", 100L);

        Team arsenal = persistTeam("Arsenal", 42L);
        Team chelsea = persistTeam("Chelsea", 49L);

        persistTransfer(
                player,
                chelsea,
                arsenal,
                "Loan",
                TRANSFER_DATE
        );

        flushAndClear();

        // when
        Optional<Transfer> result =
                transferRepository.findTransferWithTeams(
                        chelsea.getId(),
                        arsenal.getId(),
                        player.getId(),
                        TRANSFER_DATE.plusDays(1)
                );

        // then
        assertThat(result).isEmpty();
    }


    @Test
    @DisplayName("영입 팀과 방출 팀의 방향이 다르면 다른 이적으로 판단한다")
    void findTransferWithTeams_reversedTeams() {

        // given
        Player player = persistPlayer("Saka", 100L);

        Team arsenal = persistTeam("Arsenal", 42L);
        Team chelsea = persistTeam("Chelsea", 49L);

        persistTransfer(
                player,
                chelsea,
                arsenal,
                "Loan",
                TRANSFER_DATE
        );

        flushAndClear();

        // when
        Optional<Transfer> result =
                transferRepository.findTransferWithTeams(
                        arsenal.getId(),
                        chelsea.getId(),
                        player.getId(),
                        TRANSFER_DATE
                );

        // then
        assertThat(result).isEmpty();
    }


    @Test
    @DisplayName("중복 이적 조회 시 두 Team만 Fetch Join하여 조회한다")
    void findTransferWithTeams_fetchJoin() {

        // given
        Player player = persistPlayer("Saka", 100L);

        Team arsenal = persistTeam("Arsenal", 42L);
        Team chelsea = persistTeam("Chelsea", 49L);

        persistTransfer(
                player,
                chelsea,
                arsenal,
                "Loan",
                TRANSFER_DATE
        );

        Long playerId = player.getId();
        Long inTeamId = chelsea.getId();
        Long outTeamId = arsenal.getId();

        flushAndClear();

        Statistics statistics = getStatistics();
        boolean previouslyEnabled =
                statistics.isStatisticsEnabled();

        statistics.setStatisticsEnabled(true);
        statistics.clear();

        try {
            // when
            Transfer result = transferRepository
                    .findTransferWithTeams(
                            inTeamId,
                            outTeamId,
                            playerId,
                            TRANSFER_DATE
                    )
                    .orElseThrow();

            // then
            assertThat(statistics.getPrepareStatementCount())
                    .isEqualTo(1L);

            assertThat(Hibernate.isInitialized(result.getInTeam()))
                    .isTrue();

            assertThat(Hibernate.isInitialized(result.getOutTeam()))
                    .isTrue();

            assertThat(Hibernate.isInitialized(result.getPlayer()))
                    .isFalse();

            assertThat(result.getInTeam().getDisplayName())
                    .isEqualTo("Chelsea");

            assertThat(result.getOutTeam().getDisplayName())
                    .isEqualTo("Arsenal");

            assertThat(result.getTransferType())
                    .isEqualTo("Loan");

            assertThat(result.getTransferDate())
                    .isEqualTo(TRANSFER_DATE);

            assertThat(statistics.getPrepareStatementCount())
                    .isEqualTo(1L);

            // Fetch Join하지 않은 Player의 일반 필드에 접근
            assertThat(result.getPlayer().getPlayerName())
                    .isEqualTo("Saka");

            assertThat(Hibernate.isInitialized(result.getPlayer()))
                    .isTrue();

            assertThat(statistics.getPrepareStatementCount())
                    .isEqualTo(2L);

        } finally {
            statistics.clear();
            statistics.setStatisticsEnabled(previouslyEnabled);
        }
    }


    // ================================================
    // UNIQUE Constraint
    // ================================================

    @ParameterizedTest
    @ValueSource(strings = {"Loan", "Free", "€ 50M"})
    @DisplayName("복합 UNIQUE KEY가 동일하면 이적 유형과 관계없이 중복 저장할 수 없다")
    void save_duplicateTransfer(String transferType) {

        // given
        Player player = persistPlayer("Saka", 100L);

        Team arsenal = persistTeam("Arsenal", 42L);
        Team chelsea = persistTeam("Chelsea", 49L);

        persistTransfer(
                player,
                chelsea,
                arsenal,
                "Loan",
                TRANSFER_DATE
        );

        em.flush();

        Transfer duplicate = Transfer.createTransfer(
                player,
                chelsea,
                arsenal,
                transferType,
                TRANSFER_DATE
        );

        // when & then
        assertThatThrownBy(() -> {
            em.persist(duplicate);
            em.flush();
        }).isInstanceOf(ConstraintViolationException.class);
    }


    @Test
    @DisplayName("선수와 두 팀이 동일하더라도 이적 날짜가 다르면 저장할 수 있다")
    void save_differentTransferDate() {

        // given
        Player player = persistPlayer("Saka", 100L);

        Team arsenal = persistTeam("Arsenal", 42L);
        Team chelsea = persistTeam("Chelsea", 49L);

        Transfer transfer1 = persistTransfer(
                player,
                chelsea,
                arsenal,
                "Loan",
                TRANSFER_DATE
        );

        Transfer transfer2 = persistTransfer(
                player,
                chelsea,
                arsenal,
                "Loan",
                TRANSFER_DATE.plusYears(1)
        );

        Long playerId = player.getId();

        flushAndClear();

        // when
        List<Transfer> result = transferRepository.findPlayerTransfersWithDetail(playerId);

        // then
        assertThat(result)
                .extracting(Transfer::getId)
                .containsExactly(
                        transfer2.getId(),
                        transfer1.getId()
                );
    }


    @Test
    @DisplayName("이적 날짜와 두 팀이 동일하더라도 선수가 다르면 저장할 수 있다")
    void save_differentPlayer() {

        // given
        Player player1 = persistPlayer("Saka", 100L);
        Player player2 = persistPlayer("Rice", 200L);

        Team arsenal = persistTeam("Arsenal", 42L);
        Team chelsea = persistTeam("Chelsea", 49L);

        Transfer transfer1 = persistTransfer(
                player1,
                chelsea,
                arsenal,
                "Loan",
                TRANSFER_DATE
        );

        Transfer transfer2 = persistTransfer(
                player2,
                chelsea,
                arsenal,
                "Loan",
                TRANSFER_DATE
        );

        flushAndClear();

        // when
        Transfer result1 = transferRepository
                .findTransferWithTeams(
                        chelsea.getId(),
                        arsenal.getId(),
                        player1.getId(),
                        TRANSFER_DATE
                )
                .orElseThrow();

        Transfer result2 = transferRepository
                .findTransferWithTeams(
                        chelsea.getId(),
                        arsenal.getId(),
                        player2.getId(),
                        TRANSFER_DATE
                )
                .orElseThrow();

        // then
        assertThat(result1.getId())
                .isEqualTo(transfer1.getId());

        assertThat(result2.getId())
                .isEqualTo(transfer2.getId());

        assertThat(result1.getId())
                .isNotEqualTo(result2.getId());
    }


    @Test
    @DisplayName("선수와 이적 날짜가 동일하더라도 이적 팀이 다르면 저장할 수 있다")
    void save_differentTeams() {

        // given
        Player player = persistPlayer("Saka", 100L);

        Team arsenal = persistTeam("Arsenal", 42L);
        Team chelsea = persistTeam("Chelsea", 49L);
        Team liverpool = persistTeam("Liverpool", 40L);

        Transfer transfer1 = persistTransfer(
                player,
                chelsea,
                arsenal,
                "Loan",
                TRANSFER_DATE
        );

        Transfer transfer2 = persistTransfer(
                player,
                liverpool,
                arsenal,
                "Loan",
                TRANSFER_DATE
        );

        Transfer transfer3 = persistTransfer(
                player,
                chelsea,
                liverpool,
                "Loan",
                TRANSFER_DATE
        );

        Long playerId = player.getId();

        flushAndClear();

        // when
        List<Transfer> result =
                transferRepository.findPlayerTransfersWithDetail(playerId);

        // then
        assertThat(result)
                .extracting(Transfer::getId)
                .containsExactly(
                        transfer3.getId(),
                        transfer2.getId(),
                        transfer1.getId()
                );
    }


    // ================================================
    // Test Fixture
    // ================================================

    private Player persistPlayer(
            String playerName,
            Long apiFootballId
    ) {
        Player player =
                Player.createPlayer(playerName, apiFootballId);

        em.persist(player);

        return player;
    }


    private Team persistTeam(
            String teamName,
            Long apiFootballId
    ) {
        Team team =
                Team.createTeam(teamName, apiFootballId);

        em.persist(team);

        return team;
    }


    private Transfer persistTransfer(
            Player player,
            Team inTeam,
            Team outTeam,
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

        em.persist(transfer);

        return transfer;
    }


    private Statistics getStatistics() {
        return entityManagerFactory
                .unwrap(SessionFactory.class)
                .getStatistics();
    }


    private void flushAndClear() {
        em.flush();
        em.clear();
    }
}