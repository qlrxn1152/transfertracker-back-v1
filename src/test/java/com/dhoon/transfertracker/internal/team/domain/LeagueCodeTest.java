package com.dhoon.transfertracker.internal.team.domain;

import com.dhoon.transfertracker.internal.team.exception.InvalidLeagueCodeValueException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.*;

class LeagueCodeTest {

    // ================================================
    // API Football ID 기반 조회
    // ================================================

    @ParameterizedTest
    @EnumSource(LeagueCode.class)
    @DisplayName("API Football ID로 리그 코드를 조회한다.")
    void fromApiFootballLeagueId(LeagueCode leagueCode) {
        // given
        Long leagueApiId = leagueCode.getApiFootballLeagueId();

        // when
        LeagueCode result = LeagueCode.fromApiFootballLeagueId(leagueApiId);

        // then
        assertThat(result).isEqualTo(leagueCode);
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(longs = {0L, -1L, 999999L})
    @DisplayName("지원하지 않는 API Football ID로 조회하면 예외가 발생한다.")
    void fromApiFootballLeagueId_invalidId(Long leagueApiId) {
        // when & then
        assertThatThrownBy(() ->
                LeagueCode.fromApiFootballLeagueId(leagueApiId))
                .isInstanceOf(InvalidLeagueCodeValueException.class);
    }

    @ParameterizedTest
    @EnumSource(LeagueCode.class)
    @DisplayName("지원하는 리그 ID는 Optional에 담아 반환한다.")
    void findByApiFootballLeagueId(LeagueCode leagueCode) {
        // when & then
        assertThat(LeagueCode.findByApiFootballLeagueId(leagueCode.getApiFootballLeagueId()))
                .contains(leagueCode);
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(longs = {0L, -1L, 999999L})
    @DisplayName("지원하지 않는 리그 ID는 빈 Optional을 반환한다.")
    void findByApiFootballLeagueId_invalidId(Long leagueApiId) {
        // when & then
        assertThat(LeagueCode.findByApiFootballLeagueId(leagueApiId))
                .isEmpty();
    }

    // ================================================
    // 리그 지원 여부
    // ================================================

    @ParameterizedTest
    @EnumSource(LeagueCode.class)
    @DisplayName("정의된 모든 리그의 API Football ID를 지원한다.")
    void isSupported(LeagueCode leagueCode) {
        // when & then
        assertThat(LeagueCode.isSupported(
                leagueCode.getApiFootballLeagueId()
        )).isTrue();
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(longs = {0L, -1L, 999999L})
    @DisplayName("정의되지 않은 리그 ID는 지원하지 않는다.")
    void isSupported_invalidId(Long leagueApiId) {
        // when & then
        assertThat(LeagueCode.isSupported(leagueApiId))
                .isFalse();
    }

    @Test
    @DisplayName("각 리그의 API Football ID는 중복되지 않는다.")
    void apiFootballLeagueId_unique() {
        // when & then
        assertThat(LeagueCode.values())
                .extracting(LeagueCode::getApiFootballLeagueId)
                .doesNotHaveDuplicates();
    }

    @Test
    @DisplayName("주요 리그의 API Football ID가 올바르게 정의되어 있다.")
    void apiFootballLeagueId_mapping() {
        // when & then
        assertThat(LeagueCode.EPL.getApiFootballLeagueId())
                .isEqualTo(39L);

        assertThat(LeagueCode.LA_LIGA.getApiFootballLeagueId())
                .isEqualTo(140L);

        assertThat(LeagueCode.BUNDESLIGA.getApiFootballLeagueId())
                .isEqualTo(78L);

        assertThat(LeagueCode.SERIE_A.getApiFootballLeagueId())
                .isEqualTo(135L);

        assertThat(LeagueCode.LIGUE_1.getApiFootballLeagueId())
                .isEqualTo(61L);

        assertThat(LeagueCode.K_LEAGUE.getApiFootballLeagueId())
                .isEqualTo(292L);
    }

    // ================================================
    // 국내 정규 리그 여부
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
    @DisplayName("국내 정규 리그는 true를 반환한다.")
    void isDomesticLeague(LeagueCode leagueCode) {
        // when & then
        assertThat(leagueCode.isDomesticLeague()).isTrue();
    }

    @ParameterizedTest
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
    @DisplayName("클럽 대항전, 컵대회, 국가대표 대회는 false를 반환한다.")
    void isDomesticLeague_false(LeagueCode leagueCode) {
        // when & then
        assertThat(leagueCode.isDomesticLeague()).isFalse();
    }

    // ================================================
    // 시즌 계산
    // ================================================

    @ParameterizedTest
    @EnumSource(
            value = LeagueCode.class,
            names = {
                    "EPL",
                    "LA_LIGA",
                    "BUNDESLIGA",
                    "SERIE_A",
                    "LIGUE_1"
            }
    )
    @DisplayName("추춘제 리그는 7월 이전이면 이전 연도를 반환한다.")
    void resolveSeason_beforeJuly(LeagueCode leagueCode) {
        // given
        LocalDate date = LocalDate.of(2026, 6, 30);

        // when
        int season = leagueCode.resolveSeason(date);

        // then
        assertThat(season).isEqualTo(2025);
    }

    @ParameterizedTest
    @EnumSource(
            value = LeagueCode.class,
            names = {
                    "EPL",
                    "LA_LIGA",
                    "BUNDESLIGA",
                    "SERIE_A",
                    "LIGUE_1"
            }
    )
    @DisplayName("추춘제 리그는 7월부터 현재 연도를 반환한다.")
    void resolveSeason_fromJuly(LeagueCode leagueCode) {
        // given
        LocalDate date = LocalDate.of(2026, 7, 1);

        // when
        int season = leagueCode.resolveSeason(date);

        // then
        assertThat(season).isEqualTo(2026);
    }

    @ParameterizedTest
    @EnumSource(
            value = LeagueCode.class,
            names = {
                    "K_LEAGUE",
                    "J_LEAGUE",
                    "ELITESERIEN",
                    "ALLSVENSKAN"
            }
    )
    @DisplayName("현재 연도를 시즌으로 사용하는 리그의 시즌을 계산한다.")
    void resolveSeason_calendarYear(LeagueCode leagueCode) {
        // given
        LocalDate firstDay = LocalDate.of(2026, 1, 1);
        LocalDate lastDay = LocalDate.of(2026, 12, 31);

        // when & then
        assertThat(leagueCode.resolveSeason(firstDay))
                .isEqualTo(2026);

        assertThat(leagueCode.resolveSeason(lastDay))
                .isEqualTo(2026);
    }

    @Test
    @DisplayName("월드컵은 날짜를 기반으로 시즌을 계산할 수 없다.")
    void resolveSeason_worldCup() {
        // given
        LocalDate date = LocalDate.of(2026, 6, 1);

        // when & then
        assertThatThrownBy(() ->
                LeagueCode.WORLD_CUP.resolveSeason(date))
                .isInstanceOf(IllegalStateException.class);
    }
}