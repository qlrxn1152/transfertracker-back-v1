package com.dhoon.transfertracker.internal.teamplayer.repository;

import com.dhoon.transfertracker.TransferTrackerApplication;
import com.dhoon.transfertracker.internal.player.domain.Player;
import com.dhoon.transfertracker.internal.team.domain.Team;
import com.dhoon.transfertracker.internal.teamplayer.domain.TeamPlayer;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.PersistenceContext;
import org.hibernate.Hibernate;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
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

import java.util.Optional;

import static org.assertj.core.api.Assertions.*;

@DataJpaTest
@Testcontainers
@ActiveProfiles("test")
@ContextConfiguration(classes = TransferTrackerApplication.class)
@AutoConfigureTestDatabase(
        replace = AutoConfigureTestDatabase.Replace.NONE
)
class TeamPlayerRepositoryTest {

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
    private TeamPlayerRepository teamPlayerRepository;

    @Autowired
    private EntityManagerFactory entityManagerFactory;

    @PersistenceContext
    private EntityManager em;


    @Test
    @DisplayName("선수 ID로 해당 선수의 소속 팀 정보를 조회할 수 있다")
    void findByPlayerId_success() {

        // given
        Player player = persistPlayer("Bukayo Saka", 100L);
        Team team = persistTeam("Arsenal", 42L);

        TeamPlayer teamPlayer = persistTeamPlayer(team, player);

        Long playerId = player.getId();
        Long teamId = team.getId();
        Long teamPlayerId = teamPlayer.getId();

        flushAndClear();

        // when
        Optional<TeamPlayer> result = teamPlayerRepository.findByPlayerId(playerId);

        // then
        assertThat(result).isPresent();

        TeamPlayer response = result.orElseThrow();

        assertThat(response.getId()).isEqualTo(teamPlayerId);
        assertThat(response.getPlayer().getId()).isEqualTo(playerId);
        assertThat(response.getPlayer().getDisplayName()).isEqualTo("Bukayo Saka");

        assertThat(response.getTeam().getId()).isEqualTo(teamId);
        assertThat(response.getTeam().getDisplayName()).isEqualTo("Arsenal");
    }


    @Test
    @DisplayName("소속 팀이 없는 선수는 빈 Optional을 반환한다")
    void findByPlayerId_withoutTeam() {

        // given
        Player player = persistPlayer("Free Agent", 200L);

        Long playerId = player.getId();

        flushAndClear();

        // when
        Optional<TeamPlayer> result = teamPlayerRepository.findByPlayerId(playerId);

        // then
        assertThat(result).isEmpty();
    }


    @Test
    @DisplayName("존재하지 않는 선수 ID로 조회하면 빈 Optional을 반환한다")
    void findByPlayerId_notFound() {

        // given
        Long playerId = Long.MAX_VALUE;

        // when
        Optional<TeamPlayer> result = teamPlayerRepository.findByPlayerId(playerId);

        // then
        assertThat(result).isEmpty();
    }


    @Test
    @DisplayName("TeamPlayer 조회 시 Player와 Team을 하나의 SQL로 조회한다")
    void findByPlayerId_fetchJoin() {

        // given
        Player player = persistPlayer("Bukayo Saka", 100L);
        Team team = persistTeam("Arsenal", 42L);

        persistTeamPlayer(team, player);

        Long playerId = player.getId();

        flushAndClear();

        Statistics statistics = entityManagerFactory
                .unwrap(SessionFactory.class)
                .getStatistics();

        boolean previouslyEnabled = statistics.isStatisticsEnabled();

        statistics.setStatisticsEnabled(true);
        statistics.clear();

        try {

            // when
            TeamPlayer result = teamPlayerRepository.findByPlayerId(playerId)
                    .orElseThrow();

            // then - 연관 객체 초기화 여부
            assertThat(Hibernate.isInitialized(result.getPlayer()))
                    .isTrue();

            assertThat(Hibernate.isInitialized(result.getTeam()))
                    .isTrue();

            // then - 최초 조회 SQL 실행 횟수
            assertThat(statistics.getPrepareStatementCount())
                    .isEqualTo(1L);

            // then - 연관 객체 실제 접근
            assertThat(result.getPlayer().getDisplayName())
                    .isEqualTo("Bukayo Saka");

            assertThat(result.getPlayer().getApiFootballId())
                    .isEqualTo(100L);

            assertThat(result.getTeam().getDisplayName())
                    .isEqualTo("Arsenal");

            // then - 연관 객체 접근 후에도 추가 SQL이 없어야 한다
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
        Player player = Player.createPlayer(
                playerName,
                apiFootballId
        );

        em.persist(player);

        return player;
    }


    private Team persistTeam(
            String teamName,
            Long apiFootballId
    ) {
        Team team = Team.createTeam(
                teamName,
                apiFootballId
        );

        em.persist(team);

        return team;
    }


    private TeamPlayer persistTeamPlayer(
            Team team,
            Player player
    ) {
        TeamPlayer teamPlayer = TeamPlayer.createTeamPlayer(team, player);

        em.persist(teamPlayer);

        return teamPlayer;
    }


    private void flushAndClear() {
        em.flush();
        em.clear();
    }
}