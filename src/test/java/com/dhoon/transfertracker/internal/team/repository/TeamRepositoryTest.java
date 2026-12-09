package com.dhoon.transfertracker.internal.team.repository;

import com.dhoon.transfertracker.TransferTrackerApplication;
import com.dhoon.transfertracker.config.QueryDslConfig;
import com.dhoon.transfertracker.internal.team.domain.LeagueCode;
import com.dhoon.transfertracker.internal.team.domain.Team;
import com.querydsl.jpa.impl.JPAQueryFactory;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.jpa.repository.support.Querydsl;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.mysql.MySQLContainer;

import java.util.List;

import static org.assertj.core.api.Assertions.*;

@DataJpaTest
@Testcontainers
@Import(QueryDslConfig.class)
@ActiveProfiles("test")
@ContextConfiguration(classes = TransferTrackerApplication.class)
@AutoConfigureTestDatabase(
        replace = AutoConfigureTestDatabase.Replace.NONE
)
class TeamRepositoryTest {

    @Container
    static MySQLContainer mysql = new MySQLContainer("mysql:8.4");

    @DynamicPropertySource
    static void configureProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", mysql::getJdbcUrl);
        registry.add("spring.datasource.username", mysql::getUsername);
        registry.add("spring.datasource.password", mysql::getPassword);
    }

    @PersistenceContext
    private EntityManager em;

    @Autowired
    private TeamRepository teamRepository;

    // =========================================================
    // Team 저장
    // =========================================================

    @Test
    @DisplayName("팀의 모든 정보를 정상적으로 저장한다.")
    void saveTeam() {
        // given
        Team team = Team.createTeam("Arsenal", 42L);
        team.assignKoTeamName("아스널");
        team.assignTeamLeague(LeagueCode.EPL);

        // when
        Team savedTeam = teamRepository.saveAndFlush(team);

        em.clear();

        // then
        Team foundTeam = teamRepository.findById(savedTeam.getId())
                .orElseThrow();

        assertThat(foundTeam.getId()).isNotNull();
        assertThat(foundTeam.getTeamName()).isEqualTo("Arsenal");
        assertThat(foundTeam.getApiFootballId()).isEqualTo(42L);
        assertThat(foundTeam.getTeamNameKo()).isEqualTo("아스널");
        assertThat(foundTeam.getLeagueCode()).isEqualTo(LeagueCode.EPL);
    }

    @Test
    @DisplayName("한국어 이름과 리그가 없는 팀도 저장할 수 있다.")
    void saveTeam_withoutOptionalFields() {
        // given
        Team team = Team.createTeam("Arsenal", 42L);

        // when
        Team savedTeam = teamRepository.saveAndFlush(team);

        em.clear();

        // then
        Team foundTeam = teamRepository.findById(savedTeam.getId())
                .orElseThrow();

        assertThat(foundTeam.getTeamNameKo()).isNull();
        assertThat(foundTeam.getLeagueCode()).isNull();
    }

    @Test
    @DisplayName("동일한 API Football ID를 가진 팀은 중복 저장할 수 없다.")
    void saveTeam_duplicateApiFootballId() {
        // given
        teamRepository.saveAndFlush(
                Team.createTeam("Arsenal", 42L)
        );

        Team duplicateTeam = Team.createTeam("Another Team", 42L);

        // when & then
        assertThatThrownBy(() ->
                teamRepository.saveAndFlush(duplicateTeam))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    @DisplayName("API Football ID가 다르면 영문 이름이 같아도 저장할 수 있다.")
    void saveTeam_duplicateEnglishName() {
        // given
        Team team1 = Team.createTeam("United", 1001L);
        Team team2 = Team.createTeam("United", 1002L);

        // when
        teamRepository.saveAllAndFlush(List.of(team1, team2));

        em.clear();

        // then
        List<Team> teams =
                teamRepository.findAllByAnyDisplayName("United");

        assertThat(teams)
                .extracting(Team::getApiFootballId)
                .containsExactlyInAnyOrder(1001L, 1002L);
    }

    @Test
    @DisplayName("API Football ID가 다르면 한국어 이름이 같아도 저장할 수 있다.")
    void saveTeam_duplicateKoreanName() {
        // given
        Team team1 = Team.createTeam("United FC", 1001L);
        Team team2 = Team.createTeam("United City", 1002L);

        team1.assignKoTeamName("유나이티드");
        team2.assignKoTeamName("유나이티드");

        // when
        teamRepository.saveAllAndFlush(List.of(team1, team2));

        em.clear();

        // then
        List<Team> teams =
                teamRepository.findAllByAnyDisplayName("유나이티드");

        assertThat(teams)
                .extracting(Team::getApiFootballId)
                .containsExactlyInAnyOrder(1001L, 1002L);
    }

    // =========================================================
    // 이름 기반 조회
    // =========================================================

    @ParameterizedTest
    @ValueSource(strings = {
            "Arsenal",
            "ARSENAL",
            "arsenal",
            "ArSeNaL",
            "아스널"
    })
    @DisplayName("영문과 한국어 이름으로 동일한 팀을 조회할 수 있다.")
    void findAllByAnyDisplayName(String teamName) {
        // given
        Team arsenal = Team.createTeam("Arsenal", 42L);
        arsenal.assignKoTeamName("아스널");

        Team chelsea = Team.createTeam("Chelsea", 49L);
        chelsea.assignKoTeamName("첼시");

        teamRepository.saveAllAndFlush(List.of(arsenal, chelsea));

        em.clear();

        // when
        List<Team> teams =
                teamRepository.findAllByAnyDisplayName(teamName);

        // then
        assertThat(teams)
                .extracting(Team::getApiFootballId)
                .containsExactly(42L);
    }

    @Test
    @DisplayName("한국어 이름이 없는 팀도 영문 이름으로 조회할 수 있다.")
    void findAllByAnyDisplayName_withoutKoreanName() {
        // given
        teamRepository.saveAndFlush(
                Team.createTeam("Arsenal", 42L)
        );

        em.clear();

        // when
        List<Team> teams =
                teamRepository.findAllByAnyDisplayName("Arsenal");

        // then
        assertThat(teams)
                .extracting(Team::getApiFootballId)
                .containsExactly(42L);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "Manchester",
            "United",
            "맨체스터",
            "유나이티드"
    })
    @DisplayName("팀 이름이 부분적으로만 일치하면 조회하지 않는다.")
    void findAllByAnyDisplayName_partialMatch(String teamName) {
        // given
        Team team = Team.createTeam("Manchester United", 33L);
        team.assignKoTeamName("맨체스터 유나이티드");

        teamRepository.saveAndFlush(team);

        em.clear();

        // when
        List<Team> teams =
                teamRepository.findAllByAnyDisplayName(teamName);

        // then
        assertThat(teams).isEmpty();
    }

    @Test
    @DisplayName("영문 이름 또는 한국어 이름이 일치하는 모든 팀을 반환한다.")
    void findAllByAnyDisplayName_multipleMatches() {
        // given
        Team team1 = Team.createTeam("United", 1001L);

        Team team2 = Team.createTeam("Another United", 1002L);
        team2.assignKoTeamName("United");

        Team team3 = Team.createTeam("United City", 1003L);

        teamRepository.saveAllAndFlush(
                List.of(team1, team2, team3)
        );

        em.clear();

        // when
        List<Team> teams =
                teamRepository.findAllByAnyDisplayName("United");

        // then
        assertThat(teams)
                .extracting(Team::getApiFootballId)
                .containsExactlyInAnyOrder(1001L, 1002L);
    }

    @Test
    @DisplayName("영문과 한국어 이름이 모두 일치해도 동일한 팀을 한 번만 반환한다.")
    void findAllByAnyDisplayName_noDuplicateResult() {
        // given
        Team team = Team.createTeam("Arsenal", 42L);
        team.assignKoTeamName("Arsenal");

        teamRepository.saveAndFlush(team);

        em.clear();

        // when
        List<Team> teams =
                teamRepository.findAllByAnyDisplayName("Arsenal");

        // then
        assertThat(teams)
                .extracting(Team::getApiFootballId)
                .containsExactly(42L);
    }

    @Test
    @DisplayName("일치하는 팀이 존재하지 않으면 빈 리스트를 반환한다.")
    void findAllByAnyDisplayName_notFound() {
        // given
        teamRepository.saveAndFlush(
                Team.createTeam("Arsenal", 42L)
        );

        em.clear();

        // when
        List<Team> teams =
                teamRepository.findAllByAnyDisplayName("Chelsea");

        // then
        assertThat(teams).isEmpty();
    }
}