package com.dhoon.transfertracker.internal.player.repository;

import com.dhoon.transfertracker.TransferTrackerApplication;
import com.dhoon.transfertracker.internal.player.domain.Player;
import com.dhoon.transfertracker.internal.team.domain.LeagueCode;
import com.dhoon.transfertracker.internal.team.domain.Team;
import com.dhoon.transfertracker.internal.teamplayer.domain.TeamPlayer;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
import org.springframework.data.domain.Sort;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.mysql.MySQLContainer;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@Testcontainers
@ActiveProfiles("test")
@ContextConfiguration(classes = TransferTrackerApplication.class)
@AutoConfigureTestDatabase(
        replace = AutoConfigureTestDatabase.Replace.NONE
)
class PlayerRepositoryTest {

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
    private PlayerRepository playerRepository;

    @PersistenceContext
    private EntityManager em;

    private Player saka;
    private Player rice;
    private Player palmer;
    private Player yamal;
    private Player unassignedPlayer;

    private Long arsenalId;
    private Long barcelonaId;

    private static final Sort DEFAULT_SORT =
            Sort.by(
                    Sort.Order.asc("playerName"),
                    Sort.Order.asc("id")
            );

    private static final Pageable DEFAULT_PAGEABLE =
            PageRequest.of(0, 50, DEFAULT_SORT);


    @BeforeEach
    void setUp() {

        Team arsenal = persistTeam(
                "Arsenal", 42L, LeagueCode.EPL
        );

        Team chelsea = persistTeam(
                "Chelsea", 49L, LeagueCode.EPL
        );

        Team barcelona = persistTeam(
                "Barcelona", 529L, LeagueCode.LA_LIGA
        );

        arsenalId = arsenal.getId();
        barcelonaId = barcelona.getId();

        saka = persistPlayer(
                "Bukayo Saka", "부카요 사카", 100L
        );

        rice = persistPlayer(
                "Declan Rice", "데클란 라이스", 200L
        );

        palmer = persistPlayer(
                "Cole Palmer", "콜 파머", 300L
        );

        yamal = persistPlayer(
                "Lamine Yamal", "라민 야말", 400L
        );

        unassignedPlayer = persistPlayer(
                "John Palmer", "존 파머", 500L
        );

        persistTeamPlayer(arsenal, saka);
        persistTeamPlayer(arsenal, rice);
        persistTeamPlayer(chelsea, palmer);
        persistTeamPlayer(barcelona, yamal);

        em.flush();
        em.clear();
    }


    @Test
    @DisplayName("검색 조건이 없으면 소속 팀 여부와 관계없이 모든 선수를 조회한다")
    void findPlayers_withoutConditions() {

        // when
        Slice<Player> result = playerRepository.findPlayers(
                "",
                null,
                null,
                DEFAULT_PAGEABLE
        );

        // then
        assertThat(result.getContent())
                .extracting(Player::getId)
                .containsExactly(
                        saka.getId(),
                        palmer.getId(),
                        rice.getId(),
                        unassignedPlayer.getId(),
                        yamal.getId()
                );

        assertThat(result.hasNext()).isFalse();
        assertThat(result.hasPrevious()).isFalse();
    }


    @ParameterizedTest
    @ValueSource(strings = {
            "saka",
            "SAKA",
            "Saka",
            "Bukayo",
            "사카",
            "부카요"
    })
    @DisplayName("영문 및 한국어 이름으로 부분 검색할 수 있다")
    void findPlayers_byKeyword(String keyword) {

        // when
        Slice<Player> result = playerRepository.findPlayers(
                keyword,
                null,
                null,
                DEFAULT_PAGEABLE
        );

        // then
        assertThat(result.getContent())
                .extracting(Player::getId)
                .containsExactly(saka.getId());
    }


    @ParameterizedTest
    @ValueSource(strings = {"Palmer", "palmer", "파머"})
    @DisplayName("동일 검색어에 해당하는 팀 소속 선수와 미소속 선수를 모두 조회한다")
    void findPlayers_withAssignedAndUnassignedPlayers(
            String keyword
    ) {

        // when
        Slice<Player> result = playerRepository.findPlayers(
                keyword,
                null,
                null,
                DEFAULT_PAGEABLE
        );

        // then
        assertThat(result.getContent())
                .extracting(Player::getId)
                .containsExactly(
                        palmer.getId(),
                        unassignedPlayer.getId()
                );
    }


    @Test
    @DisplayName("한국어 이름이 없는 선수도 영문 이름으로 검색할 수 있다")
    void findPlayers_withoutKoreanName() {

        // given
        Player player = Player.createPlayer(
                "Martin Odegaard",
                600L
        );

        em.persist(player);

        Long playerId = player.getId();

        em.flush();
        em.clear();

        // when
        Slice<Player> result = playerRepository.findPlayers(
                "odegaard",
                null,
                null,
                DEFAULT_PAGEABLE
        );

        // then
        assertThat(result.getContent())
                .extracting(Player::getId)
                .containsExactly(playerId);
    }


    @Test
    @DisplayName("리그 코드로 해당 리그에 소속된 선수만 조회한다")
    void findPlayers_byLeagueCode() {

        // when
        Slice<Player> result = playerRepository.findPlayers(
                "",
                LeagueCode.EPL,
                null,
                DEFAULT_PAGEABLE
        );

        // then
        assertThat(result.getContent())
                .extracting(Player::getId)
                .containsExactly(
                        saka.getId(),
                        palmer.getId(),
                        rice.getId()
                );
    }


    @Test
    @DisplayName("팀 ID로 해당 팀에 소속된 선수만 조회한다")
    void findPlayers_byTeamId() {

        // when
        Slice<Player> result = playerRepository.findPlayers(
                "",
                null,
                arsenalId,
                DEFAULT_PAGEABLE
        );

        // then
        assertThat(result.getContent())
                .extracting(Player::getId)
                .containsExactly(
                        saka.getId(),
                        rice.getId()
                );
    }


    @Test
    @DisplayName("검색어가 일치해도 리그 조건을 만족하지 않으면 제외한다")
    void findPlayers_byKeywordAndLeagueCode() {

        // when
        Slice<Player> result = playerRepository.findPlayers(
                "Palmer",
                LeagueCode.EPL,
                null,
                DEFAULT_PAGEABLE
        );

        // then
        assertThat(result.getContent())
                .extracting(Player::getId)
                .containsExactly(palmer.getId());
    }


    @Test
    @DisplayName("검색어와 팀 ID를 동시에 만족하는 선수만 조회한다")
    void findPlayers_byKeywordAndTeamId() {

        // when
        Slice<Player> result = playerRepository.findPlayers(
                "saka",
                null,
                arsenalId,
                DEFAULT_PAGEABLE
        );

        // then
        assertThat(result.getContent())
                .extracting(Player::getId)
                .containsExactly(saka.getId());
    }


    @Test
    @DisplayName("모든 검색 조건을 만족하는 선수만 조회한다")
    void findPlayers_withAllConditions() {

        // when
        Slice<Player> result = playerRepository.findPlayers(
                "saka",
                LeagueCode.EPL,
                arsenalId,
                DEFAULT_PAGEABLE
        );

        // then
        assertThat(result.getContent())
                .extracting(Player::getId)
                .containsExactly(saka.getId());
    }


    @Test
    @DisplayName("리그와 팀 조건이 일치하지 않으면 빈 목록을 반환한다")
    void findPlayers_mismatchedLeagueAndTeam() {

        // when
        Slice<Player> result = playerRepository.findPlayers(
                "",
                LeagueCode.EPL,
                barcelonaId,
                DEFAULT_PAGEABLE
        );

        // then
        assertThat(result.getContent()).isEmpty();

        assertThat(result.hasNext()).isFalse();
        assertThat(result.hasPrevious()).isFalse();
    }


    @Test
    @DisplayName("검색어와 일치하는 선수가 없으면 빈 목록을 반환한다")
    void findPlayers_notFound() {

        // when
        Slice<Player> result = playerRepository.findPlayers(
                "unknown-player",
                null,
                null,
                DEFAULT_PAGEABLE
        );

        // then
        assertThat(result.getContent()).isEmpty();

        assertThat(result.hasNext()).isFalse();
        assertThat(result.hasPrevious()).isFalse();
    }


    @Test
    @DisplayName("존재하지 않는 팀 ID를 전달하면 빈 목록을 반환한다")
    void findPlayers_notFoundTeam() {

        // when
        Slice<Player> result = playerRepository.findPlayers(
                "",
                null,
                Long.MAX_VALUE,
                DEFAULT_PAGEABLE
        );

        // then
        assertThat(result.getContent()).isEmpty();
    }


    @Test
    @DisplayName("첫 번째 페이지의 선수 목록과 페이징 정보를 반환한다")
    void findPlayers_firstPage() {

        // given
        Pageable pageable =
                PageRequest.of(0, 2, DEFAULT_SORT);

        // when
        Slice<Player> result = playerRepository.findPlayers(
                "", null, null, pageable
        );

        // then
        assertThat(result.getContent())
                .extracting(Player::getId)
                .containsExactly(
                        saka.getId(),
                        palmer.getId()
                );

        assertThat(result.getNumber()).isZero();
        assertThat(result.hasNext()).isTrue();
        assertThat(result.hasPrevious()).isFalse();
    }


    @Test
    @DisplayName("중간 페이지의 이전 및 다음 페이지 존재 여부를 반환한다")
    void findPlayers_middlePage() {

        // given
        Pageable pageable =
                PageRequest.of(1, 2, DEFAULT_SORT);

        // when
        Slice<Player> result = playerRepository.findPlayers(
                "", null, null, pageable
        );

        // then
        assertThat(result.getContent())
                .extracting(Player::getId)
                .containsExactly(
                        rice.getId(),
                        unassignedPlayer.getId()
                );

        assertThat(result.getNumber()).isEqualTo(1);
        assertThat(result.hasNext()).isTrue();
        assertThat(result.hasPrevious()).isTrue();
    }


    @Test
    @DisplayName("마지막 페이지에서는 다음 페이지가 존재하지 않는다")
    void findPlayers_lastPage() {

        // given
        Pageable pageable =
                PageRequest.of(2, 2, DEFAULT_SORT);

        // when
        Slice<Player> result = playerRepository.findPlayers(
                "", null, null, pageable
        );

        // then
        assertThat(result.getContent())
                .extracting(Player::getId)
                .containsExactly(yamal.getId());

        assertThat(result.getNumber()).isEqualTo(2);
        assertThat(result.hasNext()).isFalse();
        assertThat(result.hasPrevious()).isTrue();
    }


    @Test
    @DisplayName("조회 범위를 초과한 페이지에서도 이전 페이지 정보를 유지한다")
    void findPlayers_outOfRangePage() {

        // given
        Pageable pageable =
                PageRequest.of(10, 2, DEFAULT_SORT);

        // when
        Slice<Player> result = playerRepository.findPlayers(
                "", null, null, pageable
        );

        // then
        assertThat(result.getContent()).isEmpty();

        assertThat(result.hasNext()).isFalse();
        assertThat(result.hasPrevious()).isTrue();
    }


    @Test
    @DisplayName("검색 조건을 적용한 이후 페이지네이션을 수행한다")
    void findPlayers_filterBeforePagination() {

        // given
        Pageable pageable =
                PageRequest.of(0, 2, DEFAULT_SORT);

        // when
        Slice<Player> result = playerRepository.findPlayers(
                "",
                LeagueCode.EPL,
                arsenalId,
                pageable
        );

        // then
        assertThat(result.getContent())
                .extracting(Player::getId)
                .containsExactly(
                        saka.getId(),
                        rice.getId()
                );

        assertThat(result.hasNext()).isFalse();
        assertThat(result.hasPrevious()).isFalse();
    }


    @Test
    @DisplayName("선수 이름이 동일하면 ID 오름차순으로 정렬한다")
    void findPlayers_sameNameOrderById() {

        // given
        Player first = persistPlayer(
                "Same Player", "동일 선수", 700L
        );

        Player second = persistPlayer(
                "Same Player", "동일 선수", 800L
        );

        em.flush();
        em.clear();

        // when
        Slice<Player> result = playerRepository.findPlayers(
                "Same Player",
                null,
                null,
                DEFAULT_PAGEABLE
        );

        // then
        assertThat(result.getContent())
                .extracting(Player::getId)
                .containsExactly(
                        first.getId(),
                        second.getId()
                );
    }


    // ========================================
    // Test Fixture
    // ========================================

    private Player persistPlayer(
            String playerName,
            String playerNameKo,
            Long apiFootballId
    ) {

        Player player = Player.createPlayer(
                playerName,
                apiFootballId
        );

        player.assignKoPlayerName(playerNameKo);

        em.persist(player);

        return player;
    }


    private Team persistTeam(
            String teamName,
            Long apiFootballId,
            LeagueCode leagueCode
    ) {

        Team team = Team.createTeam(
                teamName,
                apiFootballId
        );

        team.assignTeamLeague(leagueCode);

        em.persist(team);

        return team;
    }


    private void persistTeamPlayer(
            Team team,
            Player player
    ) {

        em.persist(TeamPlayer.createTeamPlayer(team, player));
    }
}