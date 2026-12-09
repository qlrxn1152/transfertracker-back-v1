package com.dhoon.transfertracker.internal.team.repository;

import com.dhoon.transfertracker.TransferTrackerApplication;
import com.dhoon.transfertracker.config.QueryDslConfig;
import com.dhoon.transfertracker.internal.team.domain.LeagueCode;
import com.dhoon.transfertracker.internal.team.domain.Team;
import com.dhoon.transfertracker.internal.team.query.dto.request.TeamSearchCondition;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Slice;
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
@ActiveProfiles("test")
@Import(QueryDslConfig.class)
@ContextConfiguration(classes = TransferTrackerApplication.class)
@AutoConfigureTestDatabase(
        replace = AutoConfigureTestDatabase.Replace.NONE
)
class TeamQueryRepositoryTest {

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

    // ========================================================
    // 전체 조회
    // ========================================================

    @Test
    @DisplayName("검색 조건이 없으면 리그 미할당 팀을 포함한 모든 팀을 조회한다.")
    void search_withoutCondition() {
        // given
        Team arsenal = createTeam("Arsenal", "아스널", 42L, LeagueCode.EPL);
        Team chelsea = createTeam("Chelsea", "첼시", 49L, LeagueCode.EPL);
        Team korea = createTeam("South Korea", "대한민국", 17L, null);

        saveTeams(arsenal, chelsea, korea);

        TeamSearchCondition condition =
                new TeamSearchCondition(null, null, null);

        // when
        Slice<Team> result = teamRepository.search(
                condition,
                PageRequest.of(0, 20)
        );

        // then
        assertThat(result.getContent())
                .extracting(Team::getApiFootballId)
                .containsExactlyInAnyOrder(42L, 49L, 17L);

        assertThat(result.hasNext()).isFalse();
        assertThat(result.hasPrevious()).isFalse();
    }

    // ========================================================
    // 검색어 기반 조회
    // ========================================================

    @ParameterizedTest
    @ValueSource(strings = {
            "Manchester",
            "MANCHESTER",
            "manchester",
            "  Manchester  "
    })
    @DisplayName("영문 이름을 대소문자 구분 없이 부분 검색한다.")
    void search_englishKeyword(String keyword) {
        // given
        Team united = createTeam(
                "Manchester United", "맨체스터 유나이티드",
                33L, LeagueCode.EPL
        );

        Team city = createTeam(
                "Manchester City", "맨체스터 시티",
                50L, LeagueCode.EPL
        );

        Team arsenal = createTeam(
                "Arsenal", "아스널",
                42L, LeagueCode.EPL
        );

        saveTeams(united, city, arsenal);

        TeamSearchCondition condition =
                new TeamSearchCondition(keyword, null, null);

        // when
        Slice<Team> result = teamRepository.search(
                condition,
                PageRequest.of(0, 20)
        );

        // then
        assertThat(result.getContent())
                .extracting(Team::getApiFootballId)
                .containsExactlyInAnyOrder(33L, 50L);
    }

    @ParameterizedTest
    @ValueSource(strings = {"맨체스터", "  맨체스터  "})
    @DisplayName("한국어 이름을 부분 검색한다.")
    void search_koreanKeyword(String keyword) {
        // given
        Team united = createTeam(
                "Manchester United", "맨체스터 유나이티드",
                33L, LeagueCode.EPL
        );

        Team city = createTeam(
                "Manchester City", "맨체스터 시티",
                50L, LeagueCode.EPL
        );

        Team arsenal = createTeam(
                "Arsenal", "아스널",
                42L, LeagueCode.EPL
        );

        saveTeams(united, city, arsenal);

        TeamSearchCondition condition =
                new TeamSearchCondition(keyword, null, null);

        // when
        Slice<Team> result = teamRepository.search(
                condition,
                PageRequest.of(0, 20)
        );

        // then
        assertThat(result.getContent())
                .extracting(Team::getApiFootballId)
                .containsExactlyInAnyOrder(33L, 50L);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "   "})
    @DisplayName("검색어가 null 또는 공백이면 이름 검색 조건을 적용하지 않는다.")
    void search_blankKeyword(String keyword) {
        // given
        Team arsenal = createTeam("Arsenal", null, 42L, LeagueCode.EPL);
        Team chelsea = createTeam("Chelsea", null, 49L, LeagueCode.EPL);
        Team madrid = createTeam("Real Madrid", null, 541L, LeagueCode.LA_LIGA);

        saveTeams(arsenal, chelsea, madrid);

        TeamSearchCondition condition =
                new TeamSearchCondition(keyword, LeagueCode.EPL, null);

        // when
        Slice<Team> result = teamRepository.search(
                condition,
                PageRequest.of(0, 20)
        );

        // then
        assertThat(result.getContent())
                .extracting(Team::getApiFootballId)
                .containsExactlyInAnyOrder(42L, 49L);
    }

    @Test
    @DisplayName("한국어 이름이 없는 팀도 영문 이름으로 검색할 수 있다.")
    void search_withoutKoreanName() {
        // given
        Team team = createTeam(
                "Manchester United", null,
                33L, LeagueCode.EPL
        );

        saveTeams(team);

        TeamSearchCondition condition =
                new TeamSearchCondition("United", null, null);

        // when
        Slice<Team> result = teamRepository.search(
                condition,
                PageRequest.of(0, 20)
        );

        // then
        assertThat(result.getContent())
                .extracting(Team::getApiFootballId)
                .containsExactly(33L);
    }

    // ========================================================
    // 리그 기반 조회
    // ========================================================

    @Test
    @DisplayName("특정 리그에 속한 팀만 조회한다.")
    void search_leagueCode() {
        // given
        Team arsenal = createTeam("Arsenal", null, 42L, LeagueCode.EPL);
        Team chelsea = createTeam("Chelsea", null, 49L, LeagueCode.EPL);
        Team madrid = createTeam("Real Madrid", null, 541L, LeagueCode.LA_LIGA);
        Team korea = createTeam("South Korea", null, 17L, null);

        saveTeams(arsenal, chelsea, madrid, korea);

        TeamSearchCondition condition =
                new TeamSearchCondition(null, LeagueCode.EPL, null);

        // when
        Slice<Team> result = teamRepository.search(
                condition,
                PageRequest.of(0, 20)
        );

        // then
        assertThat(result.getContent())
                .extracting(Team::getApiFootballId)
                .containsExactlyInAnyOrder(42L, 49L);

        assertThat(result.getContent())
                .extracting(Team::getLeagueCode)
                .containsOnly(LeagueCode.EPL);
    }

    // ========================================================
    // 팀 ID 기반 조회
    // ========================================================

    @Test
    @DisplayName("특정 팀 ID와 일치하는 팀만 조회한다.")
    void search_teamId() {
        // given
        Team arsenal = createTeam("Arsenal", null, 42L, LeagueCode.EPL);
        Team chelsea = createTeam("Chelsea", null, 49L, LeagueCode.EPL);

        saveTeams(arsenal, chelsea);

        TeamSearchCondition condition =
                new TeamSearchCondition(null, null, arsenal.getId());

        // when
        Slice<Team> result = teamRepository.search(
                condition,
                PageRequest.of(0, 20)
        );

        // then
        assertThat(result.getContent())
                .extracting(Team::getId)
                .containsExactly(arsenal.getId());
    }

    // ========================================================
    // 복합 검색
    // ========================================================

    @Test
    @DisplayName("검색어와 리그 조건을 모두 만족하는 팀만 조회한다.")
    void search_keywordAndLeagueCode() {
        // given
        Team united = createTeam(
                "Manchester United", null,
                33L, LeagueCode.EPL
        );

        Team city = createTeam(
                "Manchester City", null,
                50L, LeagueCode.EPL
        );

        Team leeds = createTeam(
                "Leeds United", null,
                63L, LeagueCode.EPL
        );

        Team anotherUnited = createTeam(
                "Test United", null,
                1001L, LeagueCode.LA_LIGA
        );

        saveTeams(united, city, leeds, anotherUnited);

        TeamSearchCondition condition =
                new TeamSearchCondition("United", LeagueCode.EPL, null);

        // when
        Slice<Team> result = teamRepository.search(
                condition,
                PageRequest.of(0, 20)
        );

        // then
        assertThat(result.getContent())
                .extracting(Team::getApiFootballId)
                .containsExactlyInAnyOrder(33L, 63L);
    }

    @Test
    @DisplayName("검색어, 리그, 팀 ID 조건을 모두 만족하는 팀만 조회한다.")
    void search_allConditions() {
        // given
        Team united = createTeam(
                "Manchester United", null,
                33L, LeagueCode.EPL
        );

        Team city = createTeam(
                "Manchester City", null,
                50L, LeagueCode.EPL
        );

        saveTeams(united, city);

        TeamSearchCondition condition =
                new TeamSearchCondition(
                        "Manchester",
                        LeagueCode.EPL,
                        united.getId()
                );

        // when
        Slice<Team> result = teamRepository.search(
                condition,
                PageRequest.of(0, 20)
        );

        // then
        assertThat(result.getContent())
                .extracting(Team::getId)
                .containsExactly(united.getId());
    }

    @Test
    @DisplayName("검색 조건 중 하나라도 만족하지 않으면 조회되지 않는다.")
    void search_conditionMismatch() {
        // given
        Team arsenal = createTeam(
                "Arsenal", null,
                42L, LeagueCode.EPL
        );

        saveTeams(arsenal);

        TeamSearchCondition condition =
                new TeamSearchCondition(
                        "Arsenal",
                        LeagueCode.LA_LIGA,
                        arsenal.getId()
                );

        // when
        Slice<Team> result = teamRepository.search(
                condition,
                PageRequest.of(0, 20)
        );

        // then
        assertThat(result.getContent()).isEmpty();
        assertThat(result.hasNext()).isFalse();
    }

    // ========================================================
    // 정렬
    // ========================================================

    @Test
    @DisplayName("한국어 팀 이름을 우선하여 오름차순으로 정렬한다.")
    void search_orderByKoreanName() {
        // given
        Team team1 = createTeam("Alpha", "다팀", 1001L, null);
        Team team2 = createTeam("Charlie", "가팀", 1002L, null);
        Team team3 = createTeam("Bravo", "나팀", 1003L, null);

        saveTeams(team1, team2, team3);

        // when
        Slice<Team> result = teamRepository.search(
                new TeamSearchCondition(null, null, null),
                PageRequest.of(0, 20)
        );

        // then
        assertThat(result.getContent())
                .extracting(Team::getTeamNameKo)
                .containsExactly("가팀", "나팀", "다팀");
    }

    @Test
    @DisplayName("한국어 이름이 없으면 영문 이름을 기준으로 정렬한다.")
    void search_orderByEnglishName() {
        // given
        Team chelsea = createTeam("Chelsea", null, 49L, null);
        Team arsenal = createTeam("Arsenal", null, 42L, null);
        Team barcelona = createTeam("Barcelona", null, 529L, null);

        saveTeams(chelsea, arsenal, barcelona);

        // when
        Slice<Team> result = teamRepository.search(
                new TeamSearchCondition(null, null, null),
                PageRequest.of(0, 20)
        );

        // then
        assertThat(result.getContent())
                .extracting(Team::getTeamName)
                .containsExactly("Arsenal", "Barcelona", "Chelsea");
    }

    @Test
    @DisplayName("한국어 이름과 영문 이름을 동일한 정렬 기준으로 사용한다.")
    void search_orderByCoalesce() {
        // given
        Team team1 = createTeam("Zebra", "Alpha", 1001L, null);
        Team team2 = createTeam("Charlie", null, 1002L, null);
        Team team3 = createTeam("Delta", "Bravo", 1003L, null);

        saveTeams(team1, team2, team3);

        // when
        Slice<Team> result = teamRepository.search(
                new TeamSearchCondition(null, null, null),
                PageRequest.of(0, 20)
        );

        // then
        assertThat(result.getContent())
                .extracting(Team::getApiFootballId)
                .containsExactly(1001L, 1003L, 1002L);
    }

    @Test
    @DisplayName("표시 이름이 같으면 팀 ID 오름차순으로 정렬한다.")
    void search_orderByIdWhenSameName() {
        // given
        Team team1 = createTeam("United", null, 1001L, null);
        Team team2 = createTeam("United", null, 1002L, null);
        Team team3 = createTeam("United", null, 1003L, null);

        saveTeams(team1, team2, team3);

        List<Long> expectedIds = List.of(
                team1.getId(),
                team2.getId(),
                team3.getId()
        ).stream().sorted().toList();

        // when
        Slice<Team> result = teamRepository.search(
                new TeamSearchCondition(null, null, null),
                PageRequest.of(0, 20)
        );

        // then
        assertThat(result.getContent())
                .extracting(Team::getId)
                .containsExactlyElementsOf(expectedIds);
    }

    // ========================================================
    // Slice 페이지네이션
    // ========================================================

    @Test
    @DisplayName("페이지 크기보다 데이터가 많으면 다음 페이지가 존재한다.")
    void search_hasNext() {
        // given
        savePaginationTeams(21);

        // when
        Slice<Team> result = teamRepository.search(
                new TeamSearchCondition(null, null, null),
                PageRequest.of(0, 20)
        );

        // then
        assertThat(result.getContent()).hasSize(20);
        assertThat(result.hasNext()).isTrue();
        assertThat(result.hasPrevious()).isFalse();
    }

    @Test
    @DisplayName("데이터 수가 페이지 크기와 같으면 다음 페이지가 존재하지 않는다.")
    void search_exactPageSize() {
        // given
        savePaginationTeams(20);

        // when
        Slice<Team> result = teamRepository.search(
                new TeamSearchCondition(null, null, null),
                PageRequest.of(0, 20)
        );

        // then
        assertThat(result.getContent()).hasSize(20);
        assertThat(result.hasNext()).isFalse();
        assertThat(result.hasPrevious()).isFalse();
    }

    @Test
    @DisplayName("다음 페이지 조회 시 이전 페이지와 데이터가 중복되지 않는다.")
    void search_nextPage() {
        // given
        savePaginationTeams(25);

        TeamSearchCondition condition =
                new TeamSearchCondition(null, null, null);

        // when
        Slice<Team> firstPage = teamRepository.search(
                condition,
                PageRequest.of(0, 20)
        );

        Slice<Team> secondPage = teamRepository.search(
                condition,
                PageRequest.of(1, 20)
        );

        // then
        assertThat(firstPage.getContent()).hasSize(20);
        assertThat(firstPage.hasNext()).isTrue();

        assertThat(secondPage.getContent()).hasSize(5);
        assertThat(secondPage.hasNext()).isFalse();
        assertThat(secondPage.hasPrevious()).isTrue();

        List<Long> firstPageIds = firstPage.getContent()
                .stream()
                .map(Team::getId)
                .toList();

        assertThat(secondPage.getContent())
                .extracting(Team::getId)
                .doesNotContainAnyElementsOf(firstPageIds);
    }

    @Test
    @DisplayName("존재하지 않는 페이지를 조회하면 빈 목록을 반환한다.")
    void search_emptyPage() {
        // given
        savePaginationTeams(10);

        // when
        Slice<Team> result = teamRepository.search(
                new TeamSearchCondition(null, null, null),
                PageRequest.of(1, 20)
        );

        // then
        assertThat(result.getContent()).isEmpty();
        assertThat(result.hasNext()).isFalse();
        assertThat(result.hasPrevious()).isTrue();
    }

    @Test
    @DisplayName("검색 결과가 없으면 빈 Slice를 반환한다.")
    void search_notFound() {
        // given
        saveTeams(
                createTeam("Arsenal", null, 42L, LeagueCode.EPL)
        );

        // when
        Slice<Team> result = teamRepository.search(
                new TeamSearchCondition("Unknown Team", null, null),
                PageRequest.of(0, 20)
        );

        // then
        assertThat(result.getContent()).isEmpty();
        assertThat(result.hasNext()).isFalse();
        assertThat(result.hasPrevious()).isFalse();
    }

    // ========================================================
    // 테스트 데이터 생성
    // ========================================================

    private Team createTeam(
            String teamName,
            String teamNameKo,
            Long apiFootballId,
            LeagueCode leagueCode
    ) {
        Team team = Team.createTeam(teamName, apiFootballId);

        if (teamNameKo != null) {
            team.assignKoTeamName(teamNameKo);
        }

        if (leagueCode != null) {
            team.assignTeamLeague(leagueCode);
        }

        return team;
    }

    private void saveTeams(Team... teams) {
        teamRepository.saveAllAndFlush(List.of(teams));
        em.clear();
    }

    private void savePaginationTeams(int count) {
        for (int i = 1; i <= count; i++) {
            Team team = Team.createTeam(
                    "Team %02d".formatted(i),
                    1000L + i
            );

            teamRepository.save(team);
        }

        em.flush();
        em.clear();
    }
}