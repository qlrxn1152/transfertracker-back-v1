package com.dhoon.transfertracker.internal.team.domain;

import com.dhoon.transfertracker.internal.team.exception.InvalidLeagueCodeValueException;
import com.dhoon.transfertracker.internal.team.exception.InvalidTeamApiIdException;
import com.dhoon.transfertracker.internal.team.exception.InvalidTeamNameException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.*;

class TeamTest {

    // ================================================
    // Team 생성
    // ================================================

    @Test
    @DisplayName("유효한 팀 이름과 API ID로 팀을 생성한다.")
    void createTeam() {
        // given
        String teamName = "Arsenal";
        Long apiFootballId = 42L;

        // when
        Team team = Team.createTeam(teamName, apiFootballId);

        // then
        assertThat(team.getTeamName()).isEqualTo(teamName);
        assertThat(team.getApiFootballId()).isEqualTo(apiFootballId);
        assertThat(team.getTeamNameKo()).isNull();
        assertThat(team.getLeagueCode()).isNull();
    }

    @Test
    @DisplayName("팀 이름의 앞뒤 공백만 제거한다.")
    void createTeam_normalizeTeamName() {
        // given
        String teamName = "   Manchester United   ";

        // when
        Team team = Team.createTeam(teamName, 33L);

        // then
        assertThat(team.getTeamName())
                .isEqualTo("Manchester United");
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(longs = {0L, -1L})
    @DisplayName("API ID가 null 또는 0 이하이면 팀을 생성할 수 없다.")
    void createTeam_invalidApiFootballId(Long apiFootballId) {
        // when & then
        assertThatThrownBy(() ->
                Team.createTeam("Arsenal", apiFootballId))
                .isInstanceOf(InvalidTeamApiIdException.class);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "   ", "null", "NULL", " Null "})
    @DisplayName("유효하지 않은 팀 이름으로 팀을 생성할 수 없다.")
    void createTeam_invalidTeamName(String teamName) {
        // when & then
        assertThatThrownBy(() ->
                Team.createTeam(teamName, 42L))
                .isInstanceOf(InvalidTeamNameException.class);
    }

    // ================================================
    // 한국어 팀 이름 할당
    // ================================================

    @Test
    @DisplayName("팀에 한국어 이름을 할당한다.")
    void assignKoTeamName() {
        // given
        Team team = Team.createTeam("Arsenal", 42L);

        // when
        team.assignKoTeamName("아스널");

        // then
        assertThat(team.getTeamNameKo()).isEqualTo("아스널");
        assertThat(team.getDisplayName()).isEqualTo("아스널");
        assertThat(team.getTeamName()).isEqualTo("Arsenal");
        assertThat(team.getApiFootballId()).isEqualTo(42L);
    }

    @Test
    @DisplayName("한국어 팀 이름의 앞뒤 공백만 제거한다.")
    void assignKoTeamName_normalizeName() {
        // given
        Team team = Team.createTeam("Manchester United", 33L);

        // when
        team.assignKoTeamName("   맨체스터 유나이티드   ");

        // then
        assertThat(team.getTeamNameKo())
                .isEqualTo("맨체스터 유나이티드");
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "   ", "null", "NULL", " Null "})
    @DisplayName("유효하지 않은 한국어 팀 이름은 할당할 수 없다.")
    void assignKoTeamName_invalidName(String teamNameKo) {
        // given
        Team team = Team.createTeam("Arsenal", 42L);

        // when & then
        assertThatThrownBy(() ->
                team.assignKoTeamName(teamNameKo))
                .isInstanceOf(InvalidTeamNameException.class);

        assertThat(team.getTeamNameKo()).isNull();
    }

    @Test
    @DisplayName("잘못된 한국어 이름을 할당하면 기존 이름을 유지한다.")
    void assignKoTeamName_preserveExistingName() {
        // given
        Team team = Team.createTeam("Arsenal", 42L);
        team.assignKoTeamName("아스널");

        // when & then
        assertThatThrownBy(() -> team.assignKoTeamName(" "))
                .isInstanceOf(InvalidTeamNameException.class);

        assertThat(team.getTeamNameKo()).isEqualTo("아스널");
    }

    // ================================================
    // 리그 할당
    // ================================================

    @ParameterizedTest
    @EnumSource(
            value = LeagueCode.class,
            names = {
                    "EPL",
                    "LA_LIGA",
                    "BUNDESLIGA",
                    "SERIE_A",
                    "LIGUE_1",
                    "K_LEAGUE",
                    "PRIMEIRA_LIGA",
                    "EREDIVISIE",
                    "BELGIAN_PRO_LEAGUE",
                    "SUPER_LIG",
                    "AUSTRIAN_BUNDESLIGA",
                    "SWISS_SUPER_LEAGUE",
                    "SCOTTISH_PREMIERSHIP",
                    "GREEK_SUPER_LEAGUE",
                    "CZECH_LIGA",
                    "DANISH_SUPERLIGA",
                    "ELITESERIEN",
                    "ALLSVENSKAN",
                    "J_LEAGUE"
            }
    )
    @DisplayName("국내 정규 리그를 팀에 할당할 수 있다.")
    void assignTeamLeague(LeagueCode leagueCode) {
        // given
        Team team = Team.createTeam("Arsenal", 42L);

        // when
        team.assignTeamLeague(leagueCode);

        // then
        assertThat(team.getLeagueCode()).isEqualTo(leagueCode);
    }

    @ParameterizedTest
    @NullSource
    @EnumSource(
            value = LeagueCode.class,
            names = {
                    "CHAMPIONS_LEAGUE",
                    "EUROPA_LEAGUE",
                    "CONFERENCE_LEAGUE",
                    "FA_CUP",
                    "EFL_CUP",
                    "WORLD_CUP"
            }
    )
    @DisplayName("국내 정규 리그가 아닌 대회와 null은 할당할 수 없다.")
    void assignTeamLeague_invalidLeagueCode(LeagueCode leagueCode) {
        // given
        Team team = Team.createTeam("Arsenal", 42L);

        // when & then
        assertThatThrownBy(() ->
                team.assignTeamLeague(leagueCode))
                .isInstanceOf(InvalidLeagueCodeValueException.class);

        assertThat(team.getLeagueCode()).isNull();
    }

    @Test
    @DisplayName("잘못된 리그를 할당하면 기존 리그를 유지한다.")
    void assignTeamLeague_preserveExistingLeague() {
        // given
        Team team = Team.createTeam("Arsenal", 42L);
        team.assignTeamLeague(LeagueCode.EPL);

        // when & then
        assertThatThrownBy(() ->
                team.assignTeamLeague(LeagueCode.CHAMPIONS_LEAGUE))
                .isInstanceOf(InvalidLeagueCodeValueException.class);

        assertThat(team.getLeagueCode()).isEqualTo(LeagueCode.EPL);
    }

    // ================================================
    // 표시 이름 조회
    // ================================================

    @Test
    @DisplayName("한국어 팀 이름이 없으면 영문 팀 이름을 반환한다.")
    void getDisplayName_withoutKoName() {
        // given
        Team team = Team.createTeam("Arsenal", 42L);

        // when
        String displayName = team.getDisplayName();

        // then
        assertThat(displayName).isEqualTo("Arsenal");
    }

    @Test
    @DisplayName("한국어 팀 이름이 존재하면 한국어 이름을 반환한다.")
    void getDisplayName_withKoName() {
        // given
        Team team = Team.createTeam("Arsenal", 42L);
        team.assignKoTeamName("아스널");

        // when
        String displayName = team.getDisplayName();

        // then
        assertThat(displayName).isEqualTo("아스널");
    }
}