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


    // ================================================
    // findByPlayerId
    // ================================================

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

        assertThat(response.getPlayer().getId())
                .isEqualTo(playerId);

        assertThat(response.getPlayer().getDisplayName())
                .isEqualTo("Bukayo Saka");

        assertThat(response.getTeam().getId())
                .isEqualTo(teamId);

        assertThat(response.getTeam().getDisplayName())
                .isEqualTo("Arsenal");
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

            // then
            assertThat(Hibernate.isInitialized(result.getPlayer()))
                    .isTrue();

            assertThat(Hibernate.isInitialized(result.getTeam()))
                    .isTrue();

            assertThat(statistics.getPrepareStatementCount())
                    .isEqualTo(1L);

            assertThat(result.getPlayer().getDisplayName())
                    .isEqualTo("Bukayo Saka");

            assertThat(result.getPlayer().getApiFootballId())
                    .isEqualTo(100L);

            assertThat(result.getTeam().getDisplayName())
                    .isEqualTo("Arsenal");

            assertThat(statistics.getPrepareStatementCount())
                    .isEqualTo(1L);

        } finally {
            statistics.clear();
            statistics.setStatisticsEnabled(previouslyEnabled);
        }
    }


    // ================================================
    // findAllByTeamIdWithPlayer
    // ================================================

    @Test
    @DisplayName("특정 팀에 소속된 선수만 조회할 수 있다")
    void findAllByTeamIdWithPlayer_success() {
        // given
        Team arsenal = persistTeam("Arsenal", 42L);
        Team chelsea = persistTeam("Chelsea", 49L);

        Player saka = persistPlayer("Saka", 100L);
        Player rice = persistPlayer("Rice", 200L);
        Player palmer = persistPlayer("Palmer", 300L);

        persistTeamPlayer(arsenal, saka);
        persistTeamPlayer(arsenal, rice);
        persistTeamPlayer(chelsea, palmer);

        Long teamId = arsenal.getId();

        flushAndClear();

        // when
        List<TeamPlayer> result = teamPlayerRepository.findAllByTeamIdWithPlayer(teamId);

        // then
        assertThat(result).hasSize(2);

        assertThat(result)
                .extracting(tp -> tp.getPlayer().getId())
                .containsExactlyInAnyOrder(
                        saka.getId(),
                        rice.getId()
                );

        assertThat(result)
                .extracting(tp -> tp.getPlayer().getId())
                .doesNotContain(palmer.getId());
    }

    @Test
    @DisplayName("소속 선수가 없는 팀은 빈 리스트를 반환한다")
    void findAllByTeamIdWithPlayer_empty() {
        // given
        Team arsenal = persistTeam("Arsenal", 42L);
        Team chelsea = persistTeam("Chelsea", 49L);

        Player palmer = persistPlayer("Palmer", 100L);

        persistTeamPlayer(chelsea, palmer);

        Long teamId = arsenal.getId();

        flushAndClear();

        // when
        List<TeamPlayer> result = teamPlayerRepository.findAllByTeamIdWithPlayer(teamId);

        // then
        assertThat(result).isEmpty();
    }

    @Test
    @DisplayName("존재하지 않는 팀 ID로 조회하면 빈 리스트를 반환한다")
    void findAllByTeamIdWithPlayer_notFound() {
        // given
        Long teamId = Long.MAX_VALUE;

        // when
        List<TeamPlayer> result = teamPlayerRepository.findAllByTeamIdWithPlayer(teamId);

        // then
        assertThat(result).isEmpty();
    }

    @Test
    @DisplayName("선수의 한글 이름을 기준으로 오름차순 정렬한다")
    void findAllByTeamIdWithPlayer_orderByKoreanName() {
        // given
        Team team = persistTeam("Arsenal", 42L);

        Player saka = persistPlayer("Saka", 100L);
        saka.assignKoPlayerName("사카");

        Player odegaard = persistPlayer("Odegaard", 200L);
        odegaard.assignKoPlayerName("외데고르");

        Player rice = persistPlayer("Rice", 300L);
        rice.assignKoPlayerName("라이스");

        persistTeamPlayer(team, saka);
        persistTeamPlayer(team, odegaard);
        persistTeamPlayer(team, rice);

        Long teamId = team.getId();

        flushAndClear();

        // when
        List<TeamPlayer> result = teamPlayerRepository.findAllByTeamIdWithPlayer(teamId);

        // then
        assertThat(result)
                .extracting(tp -> tp.getPlayer().getDisplayName())
                .containsExactly(
                        "라이스",
                        "사카",
                        "외데고르"
                );
    }

    @Test
    @DisplayName("한글 이름이 없는 선수는 영문 이름을 기준으로 정렬한다")
    void findAllByTeamIdWithPlayer_orderByEnglishName() {
        // given
        Team team = persistTeam("Arsenal", 42L);

        Player white = persistPlayer("White", 100L);
        Player saka = persistPlayer("Saka", 200L);
        Player rice = persistPlayer("Rice", 300L);

        persistTeamPlayer(team, white);
        persistTeamPlayer(team, saka);
        persistTeamPlayer(team, rice);

        Long teamId = team.getId();

        flushAndClear();

        // when
        List<TeamPlayer> result =
                teamPlayerRepository.findAllByTeamIdWithPlayer(teamId);

        // then
        assertThat(result)
                .extracting(tp -> tp.getPlayer().getDisplayName())
                .containsExactly(
                        "Rice",
                        "Saka",
                        "White"
                );
    }

    @Test
    @DisplayName("표시 이름이 동일한 선수는 Player ID 오름차순으로 정렬한다")
    void findAllByTeamIdWithPlayer_orderBySameName() {
        // given
        Team team = persistTeam("Arsenal", 42L);

        Player player1 = persistPlayer("Player One", 100L);
        player1.assignKoPlayerName("김민수");

        Player player2 = persistPlayer("Player Two", 200L);
        player2.assignKoPlayerName("김민수");

        Player player3 = persistPlayer("Player Three", 300L);
        player3.assignKoPlayerName("김민수");

        // Player PK 생성 순서와 TeamPlayer 저장 순서를 다르게 설정
        persistTeamPlayer(team, player3);
        persistTeamPlayer(team, player1);
        persistTeamPlayer(team, player2);

        Long teamId = team.getId();

        Long playerId1 = player1.getId();
        Long playerId2 = player2.getId();
        Long playerId3 = player3.getId();

        flushAndClear();

        // when
        List<TeamPlayer> result =
                teamPlayerRepository.findAllByTeamIdWithPlayer(teamId);

        // then
        assertThat(result)
                .extracting(tp -> tp.getPlayer().getId())
                .containsExactly(
                        playerId1,
                        playerId2,
                        playerId3
                );
    }

    @Test
    @DisplayName("팀 선수단 조회 시 Player를 Fetch Join하여 추가 SQL을 실행하지 않는다")
    void findAllByTeamIdWithPlayer_fetchJoin() {
        // given
        Team team = persistTeam("Arsenal", 42L);

        Player saka = persistPlayer("Saka", 100L);
        Player rice = persistPlayer("Rice", 200L);
        Player white = persistPlayer("White", 300L);

        persistTeamPlayer(team, saka);
        persistTeamPlayer(team, rice);
        persistTeamPlayer(team, white);

        Long teamId = team.getId();

        flushAndClear();

        Statistics statistics = entityManagerFactory
                .unwrap(SessionFactory.class)
                .getStatistics();

        boolean previouslyEnabled =
                statistics.isStatisticsEnabled();

        statistics.setStatisticsEnabled(true);
        statistics.clear();

        try {
            // when
            List<TeamPlayer> result = teamPlayerRepository.findAllByTeamIdWithPlayer(teamId);

            // then
            assertThat(result).hasSize(3);

            assertThat(statistics.getPrepareStatementCount())
                    .isEqualTo(1L);

            assertThat(result).allSatisfy(teamPlayer -> {
                assertThat(
                        Hibernate.isInitialized(teamPlayer.getPlayer())
                ).isTrue();
            });

            // Player 연관 객체의 실제 필드 접근
            assertThat(result)
                    .extracting(tp -> tp.getPlayer().getDisplayName())
                    .containsExactly("Rice", "Saka", "White");

            assertThat(result)
                    .extracting(tp -> tp.getPlayer().getApiFootballId())
                    .containsExactly(200L, 100L, 300L);

            // Player 접근 이후에도 추가 SQL이 발생하지 않아야 한다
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

    private TeamPlayer persistTeamPlayer(
            Team team,
            Player player
    ) {
        TeamPlayer teamPlayer =
                TeamPlayer.createTeamPlayer(team, player);

        em.persist(teamPlayer);

        return teamPlayer;
    }

    private void flushAndClear() {
        em.flush();
        em.clear();
    }
}