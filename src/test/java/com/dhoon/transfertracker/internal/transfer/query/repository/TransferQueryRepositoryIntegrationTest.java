package com.dhoon.transfertracker.internal.transfer.query.repository;

import com.dhoon.transfertracker.config.QueryDslConfig;
import com.dhoon.transfertracker.internal.player.domain.Player;
import com.dhoon.transfertracker.internal.player.repository.PlayerRepository;
import com.dhoon.transfertracker.internal.team.domain.LeagueCode;
import com.dhoon.transfertracker.internal.team.domain.Team;
import com.dhoon.transfertracker.internal.team.repository.TeamRepository;
import com.dhoon.transfertracker.internal.transfer.domain.Transfer;
import com.dhoon.transfertracker.internal.transfer.repository.TransferRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.PersistenceContext;
import org.hibernate.Hibernate;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.context.jdbc.SqlConfig;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.mysql.MySQLContainer;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.*;

@DataJpaTest
@Testcontainers
@AutoConfigureTestDatabase(
        replace = AutoConfigureTestDatabase.Replace.NONE
)
@ActiveProfiles("test")
@Import({
        TransferQueryRepository.class,
        QueryDslConfig.class
})
class TransferQueryRepositoryIntegrationTest {

    @Container
    static MySQLContainer mysql =
            new MySQLContainer("mysql:8.4");

    @DynamicPropertySource
    static void configureDatasource(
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

        registry.add(
                "spring.datasource.driver-class-name",
                () -> "com.mysql.cj.jdbc.Driver"
        );
    }

    @Autowired
    private PlayerRepository playerRepository;

    @Autowired
    private TeamRepository teamRepository;

    @Autowired
    private TransferRepository transferRepository;

    @Autowired
    private TransferQueryRepository transferQueryRepository;

    @Autowired
    private EntityManagerFactory entityManagerFactory;

    @PersistenceContext
    private EntityManager em;

    private static final LocalDate TRANSFER_DATE =
            LocalDate.of(2026, 1, 1);


    // ================================================
    // 기본 조회
    // ================================================

    @Test
    @DisplayName("저장된 이적 기록을 실제 MySQL에서 조회한다")
    void findTransfers_success() {

        // given
        Player player = persistPlayer("Messi", 111L);

        Team inTeam = persistTeam("Barcelona", 33L);
        Team outTeam = persistTeam("PSG", 44L);

        Transfer transfer = persistTransfer(
                player,
                inTeam,
                outTeam,
                "Free",
                TRANSFER_DATE
        );

        flushAndClear();

        Pageable pageable = PageRequest.of(0, 2);

        // when
        Slice<Transfer> response =
                transferQueryRepository.findTransfers(
                        pageable, null, null, null
                );

        // then
        assertThat(response.getContent()).hasSize(1);

        Transfer found = response.getContent().getFirst();

        assertThat(found.getId())
                .isEqualTo(transfer.getId());

        assertThat(found.getPlayer().getDisplayName())
                .isEqualTo("Messi");

        assertThat(found.getInTeam().getDisplayName())
                .isEqualTo("Barcelona");

        assertThat(found.getOutTeam().getDisplayName())
                .isEqualTo("PSG");

        assertThat(found.getTransferType())
                .isEqualTo("Free");

        assertThat(found.getTransferDate())
                .isEqualTo(TRANSFER_DATE);

        assertThat(response.hasNext()).isFalse();
        assertThat(response.hasPrevious()).isFalse();

        assertThat(response.getNumber()).isZero();
        assertThat(response.getSize()).isEqualTo(2);
        assertThat(response.getNumberOfElements()).isEqualTo(1);
    }


    // ================================================
    // Slice 페이지네이션 경계 조건
    // ================================================

    @ParameterizedTest
    @CsvSource({
            "0, 0, false",
            "1, 1, false",
            "2, 2, false",
            "3, 3, false",
            "4, 3, true",
            "5, 3, true",
            "10, 3, true"
    })
    @DisplayName("조회 건수에 따라 Slice의 반환 건수와 hasNext를 판단한다")
    void findTransfers_sliceBoundary(
            int savedCount,
            int expectedCount,
            boolean expectedHasNext
    ) {

        // given
        List<Transfer> savedTransfers =
                persistTransfers(savedCount);

        flushAndClear();

        Pageable pageable = PageRequest.of(0, 3);

        // when
        Slice<Transfer> response =
                transferQueryRepository.findTransfers(
                        pageable, null, null, null
                );

        // then
        assertThat(response.getContent())
                .hasSize(expectedCount);

        assertThat(response.getNumberOfElements())
                .isEqualTo(expectedCount);

        assertThat(response.hasNext())
                .isEqualTo(expectedHasNext);

        assertThat(response.hasPrevious()).isFalse();

        assertThat(response.getNumber()).isZero();
        assertThat(response.getSize()).isEqualTo(3);

        List<Long> expectedIds = savedTransfers.stream()
                .map(Transfer::getId)
                .sorted((a, b) -> Long.compare(b, a))
                .limit(expectedCount)
                .toList();

        assertThat(response.getContent())
                .extracting(Transfer::getId)
                .containsExactlyElementsOf(expectedIds);
    }


    @Test
    @DisplayName("두 번째 페이지의 데이터와 페이지네이션 정보를 반환한다")
    void findTransfers_secondPage() {

        // given
        List<Transfer> transfers = persistTransfers(5);

        flushAndClear();

        Pageable pageable = PageRequest.of(1, 2);

        // when
        Slice<Transfer> response =
                transferQueryRepository.findTransfers(
                        pageable, null, null, null
                );

        // then
        assertThat(response.getContent())
                .extracting(Transfer::getId)
                .containsExactly(
                        transfers.get(2).getId(),
                        transfers.get(1).getId()
                );

        assertThat(response.hasNext()).isTrue();
        assertThat(response.hasPrevious()).isTrue();

        assertThat(response.getNumber()).isEqualTo(1);
        assertThat(response.getNumberOfElements()).isEqualTo(2);
    }


    @Test
    @DisplayName("마지막 페이지에서는 hasNext가 false이다")
    void findTransfers_lastPage() {

        // given
        List<Transfer> transfers = persistTransfers(5);

        flushAndClear();

        Pageable pageable = PageRequest.of(2, 2);

        // when
        Slice<Transfer> response =
                transferQueryRepository.findTransfers(
                        pageable, null, null, null
                );

        // then
        assertThat(response.getContent())
                .extracting(Transfer::getId)
                .containsExactly(transfers.getFirst().getId());

        assertThat(response.hasNext()).isFalse();
        assertThat(response.hasPrevious()).isTrue();
        assertThat(response.isLast()).isTrue();
    }


    @Test
    @DisplayName("마지막 페이지의 데이터 수가 pageSize와 같아도 hasNext는 false이다")
    void findTransfers_lastPageWithExactSize() {

        // given
        List<Transfer> transfers = persistTransfers(6);

        flushAndClear();

        Pageable pageable = PageRequest.of(1, 3);

        // when
        Slice<Transfer> response =
                transferQueryRepository.findTransfers(
                        pageable, null, null, null
                );

        // then
        assertThat(response.getContent())
                .extracting(Transfer::getId)
                .containsExactly(
                        transfers.get(2).getId(),
                        transfers.get(1).getId(),
                        transfers.get(0).getId()
                );

        assertThat(response.hasNext()).isFalse();
        assertThat(response.hasPrevious()).isTrue();
    }


    @Test
    @DisplayName("전체 조회 범위를 초과하면 빈 Slice를 반환한다")
    void findTransfers_pageOutOfRange() {

        // given
        persistTransfers(3);

        flushAndClear();

        Pageable pageable = PageRequest.of(2, 2);

        // when
        Slice<Transfer> response =
                transferQueryRepository.findTransfers(
                        pageable, null, null, null
                );

        // then
        assertThat(response.getContent()).isEmpty();

        assertThat(response.getNumberOfElements())
                .isZero();

        assertThat(response.hasNext()).isFalse();
        assertThat(response.hasPrevious()).isTrue();
    }


    @Test
    @DisplayName("여러 페이지를 조회해도 데이터가 중복되거나 누락되지 않는다")
    void findTransfers_noDuplicateAcrossPages() {

        // given
        List<Transfer> transfers = persistTransfers(7);

        flushAndClear();

        // when
        Slice<Transfer> first =
                transferQueryRepository.findTransfers(
                        PageRequest.of(0, 3),
                        null, null, null
                );

        Slice<Transfer> second =
                transferQueryRepository.findTransfers(
                        PageRequest.of(1, 3),
                        null, null, null
                );

        Slice<Transfer> third =
                transferQueryRepository.findTransfers(
                        PageRequest.of(2, 3),
                        null, null, null
                );

        // then
        assertThat(first.getContent()).hasSize(3);
        assertThat(second.getContent()).hasSize(3);
        assertThat(third.getContent()).hasSize(1);

        assertThat(first.hasNext()).isTrue();
        assertThat(second.hasNext()).isTrue();
        assertThat(third.hasNext()).isFalse();

        assertThat(first.hasPrevious()).isFalse();
        assertThat(second.hasPrevious()).isTrue();
        assertThat(third.hasPrevious()).isTrue();

        List<Long> actualIds = new ArrayList<>();

        actualIds.addAll(
                first.getContent().stream()
                        .map(Transfer::getId)
                        .toList()
        );

        actualIds.addAll(
                second.getContent().stream()
                        .map(Transfer::getId)
                        .toList()
        );

        actualIds.addAll(
                third.getContent().stream()
                        .map(Transfer::getId)
                        .toList()
        );

        List<Long> expectedIds = transfers.stream()
                .map(Transfer::getId)
                .sorted((a, b) -> Long.compare(b, a))
                .toList();

        assertThat(actualIds)
                .doesNotHaveDuplicates()
                .containsExactlyElementsOf(expectedIds);
    }


    // ================================================
    // 정렬
    // ================================================

    @Test
    @DisplayName("이적 날짜 내림차순과 동일 날짜의 PK 내림차순을 보장한다")
    void findTransfers_orderByTransferDateDescAndIdDesc() {

        // given
        Player player = persistPlayer("Messi", 111L);

        Team barcelona = persistTeam("Barcelona", 33L);
        Team psg = persistTeam("PSG", 44L);
        Team interMiami = persistTeam("Inter Miami", 55L);

        LocalDate older = LocalDate.of(2025, 1, 1);
        LocalDate newer = LocalDate.of(2026, 1, 1);

        Transfer transferA = persistTransfer(
                player,
                barcelona,
                psg,
                "Free",
                newer
        );

        Transfer transferB = persistTransfer(
                player,
                psg,
                barcelona,
                "Loan",
                older
        );

        Transfer transferC = persistTransfer(
                player,
                interMiami,
                psg,
                "Permanent",
                newer
        );

        flushAndClear();

        // when
        Slice<Transfer> response =
                transferQueryRepository.findTransfers(
                        PageRequest.of(0, 10),
                        null, null, null
                );

        // then
        assertThat(response.getContent())
                .extracting(Transfer::getId)
                .containsExactly(
                        transferC.getId(),
                        transferA.getId(),
                        transferB.getId()
                );

        assertThat(response.hasNext()).isFalse();
    }


    // ================================================
    // Team 필터
    // ================================================

    @Test
    @DisplayName("영입 팀 또는 방출 팀이 요청한 팀에 해당하는 이적만 조회한다")
    void findTransfers_filterByTeamId() {

        // given
        Player player = persistPlayer("Messi", 111L);

        Team barcelona = persistTeam("Barcelona", 33L);
        Team psg = persistTeam("PSG", 44L);
        Team interMiami = persistTeam("Inter Miami", 55L);

        Transfer transferA = persistTransfer(
                player,
                barcelona,
                psg,
                "Free",
                TRANSFER_DATE
        );

        Transfer transferB = persistTransfer(
                player,
                psg,
                barcelona,
                "Loan",
                TRANSFER_DATE.plusDays(1)
        );

        Transfer transferC = persistTransfer(
                player,
                interMiami,
                psg,
                "Permanent",
                TRANSFER_DATE.plusDays(2)
        );

        Long teamId = barcelona.getId();

        flushAndClear();

        // when
        Slice<Transfer> response =
                transferQueryRepository.findTransfers(
                        PageRequest.of(0, 10),
                        null,
                        null,
                        teamId
                );

        // then
        assertThat(response.getContent())
                .extracting(Transfer::getId)
                .containsExactly(
                        transferB.getId(),
                        transferA.getId()
                )
                .doesNotContain(transferC.getId());

        assertThat(response.hasNext()).isFalse();
    }


    @Test
    @DisplayName("존재하지 않는 팀 ID로 조회하면 빈 Slice를 반환한다")
    void findTransfers_unknownTeamId() {

        // given
        persistTransfers(3);

        flushAndClear();

        // when
        Slice<Transfer> response =
                transferQueryRepository.findTransfers(
                        PageRequest.of(0, 10),
                        null,
                        null,
                        Long.MAX_VALUE
                );

        // then
        assertThat(response.getContent()).isEmpty();
        assertThat(response.hasNext()).isFalse();
        assertThat(response.hasPrevious()).isFalse();
    }


    // ================================================
    // LeagueCode 필터
    // ================================================

    @Test
    @DisplayName("영입 팀 또는 방출 팀이 해당 리그에 속한 이적만 조회한다")
    void findTransfers_filterByLeagueCode() {

        // given
        Player player = persistPlayer("Messi", 111L);

        Team manCity = persistTeam("Manchester City", 33L);
        manCity.assignTeamLeague(LeagueCode.EPL);

        Team arsenal = persistTeam("Arsenal", 44L);
        arsenal.assignTeamLeague(LeagueCode.EPL);

        Team barcelona = persistTeam("Barcelona", 55L);
        barcelona.assignTeamLeague(LeagueCode.LA_LIGA);

        Team realMadrid = persistTeam("Real Madrid", 66L);
        realMadrid.assignTeamLeague(LeagueCode.LA_LIGA);

        Transfer transferA = persistTransfer(
                player,
                manCity,
                barcelona,
                "Free",
                TRANSFER_DATE
        );

        Transfer transferB = persistTransfer(
                player,
                realMadrid,
                arsenal,
                "Loan",
                TRANSFER_DATE.plusDays(1)
        );

        Transfer transferC = persistTransfer(
                player,
                barcelona,
                realMadrid,
                "Permanent",
                TRANSFER_DATE.plusDays(2)
        );

        flushAndClear();

        // when
        Slice<Transfer> response =
                transferQueryRepository.findTransfers(
                        PageRequest.of(0, 10),
                        null,
                        LeagueCode.EPL,
                        null
                );

        // then
        assertThat(response.getContent())
                .extracting(Transfer::getId)
                .containsExactly(
                        transferB.getId(),
                        transferA.getId()
                )
                .doesNotContain(transferC.getId());

        assertThat(response.hasNext()).isFalse();
    }


    // ================================================
    // Full Text Search
    // ================================================

    @Test
    @DisplayName("선수 이름으로 검색하면 해당 선수의 이적 기록만 반환한다")
    @Sql(
            scripts = "/sql/transfer/fulltext-setup.sql",
            executionPhase = Sql.ExecutionPhase.BEFORE_TEST_METHOD,
            config = @SqlConfig(
                    transactionMode =
                            SqlConfig.TransactionMode.ISOLATED
            )
    )
    @Sql(
            scripts = "/sql/transfer/fulltext-cleanup.sql",
            executionPhase = Sql.ExecutionPhase.AFTER_TEST_METHOD,
            config = @SqlConfig(
                    transactionMode =
                            SqlConfig.TransactionMode.ISOLATED
            )
    )
    void findTransfers_filterByKeyword() {

        // when
        Slice<Transfer> response =
                transferQueryRepository.findTransfers(
                        PageRequest.of(0, 10),
                        "Messi",
                        null,
                        null
                );

        // then
        assertThat(response.getContent()).hasSize(1);

        Transfer transfer =
                response.getContent().getFirst();

        assertThat(transfer.getPlayer().getPlayerName())
                .isEqualTo("Lionel Messi");

        assertThat(response.hasNext()).isFalse();
        assertThat(response.hasPrevious()).isFalse();
    }


    @Test
    @DisplayName("검색어와 일치하는 이적 기록이 없으면 빈 Slice를 반환한다")
    @Sql(
            scripts = "/sql/transfer/fulltext-setup.sql",
            executionPhase = Sql.ExecutionPhase.BEFORE_TEST_METHOD,
            config = @SqlConfig(
                    transactionMode =
                            SqlConfig.TransactionMode.ISOLATED
            )
    )
    @Sql(
            scripts = "/sql/transfer/fulltext-cleanup.sql",
            executionPhase = Sql.ExecutionPhase.AFTER_TEST_METHOD,
            config = @SqlConfig(
                    transactionMode =
                            SqlConfig.TransactionMode.ISOLATED
            )
    )
    void findTransfers_noMatchingResults() {

        // when
        Slice<Transfer> response =
                transferQueryRepository.findTransfers(
                        PageRequest.of(0, 10),
                        "Haaland",
                        null,
                        null
                );

        // then
        assertThat(response.getContent()).isEmpty();
        assertThat(response.hasNext()).isFalse();
        assertThat(response.hasPrevious()).isFalse();
    }


    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "   ", "\t"})
    @DisplayName("검색어가 null 또는 공백이면 검색 조건을 적용하지 않는다")
    void findTransfers_nullOrBlankKeyword(String keyword) {

        // given
        List<Transfer> transfers = persistTransfers(3);

        flushAndClear();

        // when
        Slice<Transfer> response =
                transferQueryRepository.findTransfers(
                        PageRequest.of(0, 10),
                        keyword,
                        null,
                        null
                );

        // then
        assertThat(response.getContent())
                .extracting(Transfer::getId)
                .containsExactly(
                        transfers.get(2).getId(),
                        transfers.get(1).getId(),
                        transfers.get(0).getId()
                );

        assertThat(response.hasNext()).isFalse();
    }


    // ================================================
    // 복합 검색 조건
    // ================================================

    @Test
    @DisplayName("검색어와 리그 코드 및 팀 ID 조건을 모두 만족하는 이적만 조회한다")
    @Sql(
            scripts = "/sql/transfer/fulltext-combined-setup.sql",
            executionPhase = Sql.ExecutionPhase.BEFORE_TEST_METHOD,
            config = @SqlConfig(
                    transactionMode =
                            SqlConfig.TransactionMode.ISOLATED
            )
    )
    @Sql(
            scripts = "/sql/transfer/fulltext-combined-cleanup.sql",
            executionPhase = Sql.ExecutionPhase.AFTER_TEST_METHOD,
            config = @SqlConfig(
                    transactionMode =
                            SqlConfig.TransactionMode.ISOLATED
            )
    )
    void findTransfers_combinedFilters() {

        // given
        Long barcelonaId = teamRepository
                .findByApiFootballId(910044L)
                .orElseThrow()
                .getId();

        Long messiId = playerRepository
                .findByApiFootballId(910111L)
                .orElseThrow()
                .getId();

        flushAndClear();

        // when
        Slice<Transfer> response =
                transferQueryRepository.findTransfers(
                        PageRequest.of(0, 10),
                        "Messi",
                        LeagueCode.LA_LIGA,
                        barcelonaId
                );

        // then
        assertThat(response.getContent()).hasSize(2);

        assertThat(response.getContent())
                .extracting(t -> t.getPlayer().getId())
                .containsExactly(messiId, messiId);

        assertThat(response.getContent())
                .extracting(Transfer::getTransferDate)
                .containsExactly(
                        LocalDate.of(2026, 6, 1),
                        LocalDate.of(2026, 1, 1)
                );

        assertThat(response.getContent())
                .extracting(Transfer::getTransferType)
                .containsExactly("Permanent", "Free");

        assertThat(response.getContent())
                .extracting(t -> t.getInTeam().getDisplayName())
                .containsExactly("PSG", "Barcelona");

        assertThat(response.getContent())
                .extracting(t -> t.getOutTeam().getDisplayName())
                .containsExactly("Barcelona", "PSG");

        assertThat(response.hasNext()).isFalse();
        assertThat(response.hasPrevious()).isFalse();
    }


    @Test
    @DisplayName("팀 조건과 리그 조건을 서로 다른 팀이 만족해도 조회한다")
    @Sql(
            scripts = "/sql/transfer/different-team-league-setup.sql",
            executionPhase = Sql.ExecutionPhase.BEFORE_TEST_METHOD,
            config = @SqlConfig(
                    transactionMode =
                            SqlConfig.TransactionMode.ISOLATED
            )
    )
    @Sql(
            scripts = "/sql/transfer/different-team-league-cleanup.sql",
            executionPhase = Sql.ExecutionPhase.AFTER_TEST_METHOD,
            config = @SqlConfig(
                    transactionMode =
                            SqlConfig.TransactionMode.ISOLATED
            )
    )
    void findTransfers_differentTeamMatchesLeague() {

        // given
        Long barcelonaId = teamRepository
                .findByApiFootballId(920044L)
                .orElseThrow()
                .getId();

        flushAndClear();

        // when
        Slice<Transfer> response =
                transferQueryRepository.findTransfers(
                        PageRequest.of(0, 10),
                        "Messi",
                        LeagueCode.EPL,
                        barcelonaId
                );

        // then
        assertThat(response.getContent()).hasSize(1);

        Transfer transfer =
                response.getContent().getFirst();

        assertThat(transfer.getPlayer().getDisplayName())
                .isEqualTo("Lionel Messi");

        assertThat(transfer.getInTeam().getDisplayName())
                .isEqualTo("Barcelona");

        assertThat(transfer.getOutTeam().getDisplayName())
                .isEqualTo("Arsenal");

        assertThat(transfer.getTransferType())
                .isEqualTo("Permanent");

        assertThat(transfer.getTransferDate())
                .isEqualTo(LocalDate.of(2026, 7, 1));

        assertThat(response.hasNext()).isFalse();
        assertThat(response.hasPrevious()).isFalse();
    }


    // ================================================
    // SQL 실행 횟수 및 Fetch Join
    // ================================================

    @ParameterizedTest
    @ValueSource(ints = {0, 2, 3, 4, 10})
    @DisplayName("Slice 조회 시 데이터 건수에 관계없이 하나의 SQL만 실행한다")
    void findTransfers_withoutCountQuery(int savedCount) {

        // given
        persistTransfers(savedCount);

        flushAndClear();

        Statistics statistics = getStatistics();

        boolean previouslyEnabled =
                statistics.isStatisticsEnabled();

        statistics.setStatisticsEnabled(true);
        statistics.clear();

        try {

            // when
            Slice<Transfer> response =
                    transferQueryRepository.findTransfers(
                            PageRequest.of(0, 3),
                            null, null, null
                    );

            // then
            assertThat(response.getContent())
                    .hasSize(Math.min(savedCount, 3));

            assertThat(response.hasNext())
                    .isEqualTo(savedCount > 3);

            assertThat(statistics.getPrepareStatementCount())
                    .isEqualTo(1L);

            assertThat(statistics.getQueryExecutionCount())
                    .isEqualTo(1L);

        } finally {
            statistics.clear();
            statistics.setStatisticsEnabled(previouslyEnabled);
        }
    }


    @Test
    @DisplayName("이적 목록 조회 후 연관 엔티티에 접근해도 추가 SQL이 발생하지 않는다")
    void findTransfers_fetchJoin() {

        // given
        Player player1 = persistPlayer("Messi", 111L);
        Player player2 = persistPlayer("Ronaldo", 222L);
        Player player3 = persistPlayer("Neymar", 333L);

        Team barcelona = persistTeam("Barcelona", 33L);
        Team psg = persistTeam("PSG", 44L);
        Team arsenal = persistTeam("Arsenal", 55L);
        Team chelsea = persistTeam("Chelsea", 66L);

        persistTransfer(
                player1,
                barcelona,
                psg,
                "Free",
                TRANSFER_DATE
        );

        persistTransfer(
                player2,
                arsenal,
                chelsea,
                "Permanent",
                TRANSFER_DATE.plusDays(1)
        );

        persistTransfer(
                player3,
                psg,
                barcelona,
                "Loan",
                TRANSFER_DATE.plusDays(2)
        );

        flushAndClear();

        Statistics statistics = getStatistics();

        boolean previouslyEnabled =
                statistics.isStatisticsEnabled();

        statistics.setStatisticsEnabled(true);
        statistics.clear();

        try {

            // when
            Slice<Transfer> response =
                    transferQueryRepository.findTransfers(
                            PageRequest.of(0, 10),
                            null, null, null
                    );

            // then
            assertThat(response.getContent()).hasSize(3);

            assertThat(statistics.getPrepareStatementCount())
                    .isEqualTo(1L);

            assertThat(response.getContent())
                    .allSatisfy(transfer -> {

                        assertThat(Hibernate.isInitialized(
                                transfer.getPlayer()
                        )).isTrue();

                        assertThat(Hibernate.isInitialized(
                                transfer.getInTeam()
                        )).isTrue();

                        assertThat(Hibernate.isInitialized(
                                transfer.getOutTeam()
                        )).isTrue();
                    });

            assertThat(response.getContent())
                    .extracting(t -> t.getPlayer().getDisplayName())
                    .containsExactly(
                            "Neymar",
                            "Ronaldo",
                            "Messi"
                    );

            assertThat(response.getContent())
                    .extracting(t -> t.getInTeam().getDisplayName())
                    .containsExactly(
                            "PSG",
                            "Arsenal",
                            "Barcelona"
                    );

            assertThat(response.getContent())
                    .extracting(t -> t.getOutTeam().getDisplayName())
                    .containsExactly(
                            "Barcelona",
                            "Chelsea",
                            "PSG"
                    );

            assertThat(statistics.getPrepareStatementCount())
                    .isEqualTo(1L);

        } finally {
            statistics.clear();
            statistics.setStatisticsEnabled(previouslyEnabled);
        }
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


    private List<Transfer> persistTransfers(int count) {

        Player player = persistPlayer("Messi", 111L);

        Team inTeam = persistTeam("Barcelona", 33L);
        Team outTeam = persistTeam("PSG", 44L);

        List<Transfer> transfers = new ArrayList<>();

        for (int i = 0; i < count; i++) {

            Transfer transfer = persistTransfer(
                    player,
                    inTeam,
                    outTeam,
                    "Free",
                    TRANSFER_DATE.plusDays(i)
            );

            transfers.add(transfer);
        }

        return transfers;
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