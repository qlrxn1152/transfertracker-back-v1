package com.dhoon.transfertracker.internal.team.domain;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

class LeagueCodeTest {

    @Test
    @DisplayName("확장 리그의 수집 코드는 동일한 정식 리그 코드로 변환된다")
    void convertCollectionLeague() {

        assertThat(LeagueCode.fromCollectionLeague(
                TeamCollectionLeague.EREDIVISIE))
                .contains(LeagueCode.EREDIVISIE);

        assertThat(LeagueCode.fromCollectionLeague(
                TeamCollectionLeague.J_LEAGUE))
                .contains(LeagueCode.J_LEAGUE);
    }

    @Test
    @DisplayName("확장 정규리그는 팀 소속 리그로 사용할 수 있다")
    void isDomesticLeague() {

        assertThat(LeagueCode.EREDIVISIE.isDomesticLeague())
                .isTrue();

        assertThat(LeagueCode.J_LEAGUE.isDomesticLeague())
                .isTrue();

        assertThat(LeagueCode.CHAMPIONS_LEAGUE.isDomesticLeague())
                .isFalse();
    }

    @Test
    @DisplayName("확장 리그 13개는 자동 동기화 대상에 포함된다")
    void automaticSyncIncludesExtendedLeagues() {

        assertThat(LeagueCode.automaticSyncTargets().toList())
                .contains(
                        LeagueCode.PRIMEIRA_LIGA,
                        LeagueCode.EREDIVISIE,
                        LeagueCode.BELGIAN_PRO_LEAGUE,
                        LeagueCode.SUPER_LIG,
                        LeagueCode.AUSTRIAN_BUNDESLIGA,
                        LeagueCode.SWISS_SUPER_LEAGUE,
                        LeagueCode.SCOTTISH_PREMIERSHIP,
                        LeagueCode.GREEK_SUPER_LEAGUE,
                        LeagueCode.CZECH_LIGA,
                        LeagueCode.DANISH_SUPERLIGA,
                        LeagueCode.ELITESERIEN,
                        LeagueCode.ALLSVENSKAN,
                        LeagueCode.J_LEAGUE
                );
    }

    @Test
    @DisplayName("현재 정의된 모든 리그는 자동 동기화 대상에 포함된다")
    void automaticSyncIncludesAllLeagues() {

        assertThat(LeagueCode.automaticSyncTargets().toList())
                .containsExactlyInAnyOrder(LeagueCode.values())
                .doesNotHaveDuplicates();
    }

    @Test
    @DisplayName("추춘제 리그는 7월을 기준으로 시즌을 계산한다")
    void resolveEuropeanLeagueSeason() {

        assertThat(LeagueCode.EREDIVISIE.resolveSeason(
                LocalDate.of(2026, 6, 30)))
                .isEqualTo(2025);

        assertThat(LeagueCode.EREDIVISIE.resolveSeason(
                LocalDate.of(2026, 7, 1)))
                .isEqualTo(2026);
    }

    @Test
    @DisplayName("춘추제 리그는 현재 연도를 시즌으로 사용한다")
    void resolveCalendarYearLeagueSeason() {

        LocalDate date = LocalDate.of(2026, 3, 1);

        assertThat(LeagueCode.K_LEAGUE.resolveSeason(date))
                .isEqualTo(2026);

        assertThat(LeagueCode.J_LEAGUE.resolveSeason(date))
                .isEqualTo(2026);

        assertThat(LeagueCode.ELITESERIEN.resolveSeason(date))
                .isEqualTo(2026);

        assertThat(LeagueCode.ALLSVENSKAN.resolveSeason(date))
                .isEqualTo(2026);
    }

    @Test
    @DisplayName("리그 코드와 API Football ID 계약을 유지한다")
    void apiFootballLeagueIds() {

        assertThat(LeagueCode.EPL.getApiFootballLeagueId()).isEqualTo(39L);
        assertThat(LeagueCode.LA_LIGA.getApiFootballLeagueId()).isEqualTo(140L);
        assertThat(LeagueCode.BUNDESLIGA.getApiFootballLeagueId()).isEqualTo(78L);
        assertThat(LeagueCode.SERIE_A.getApiFootballLeagueId()).isEqualTo(135L);
        assertThat(LeagueCode.LIGUE_1.getApiFootballLeagueId()).isEqualTo(61L);
        assertThat(LeagueCode.K_LEAGUE.getApiFootballLeagueId()).isEqualTo(292L);

        assertThat(LeagueCode.PRIMEIRA_LIGA.getApiFootballLeagueId()).isEqualTo(94L);
        assertThat(LeagueCode.EREDIVISIE.getApiFootballLeagueId()).isEqualTo(88L);
        assertThat(LeagueCode.BELGIAN_PRO_LEAGUE.getApiFootballLeagueId()).isEqualTo(144L);
        assertThat(LeagueCode.SUPER_LIG.getApiFootballLeagueId()).isEqualTo(203L);
        assertThat(LeagueCode.AUSTRIAN_BUNDESLIGA.getApiFootballLeagueId()).isEqualTo(218L);
        assertThat(LeagueCode.SWISS_SUPER_LEAGUE.getApiFootballLeagueId()).isEqualTo(207L);
        assertThat(LeagueCode.SCOTTISH_PREMIERSHIP.getApiFootballLeagueId()).isEqualTo(179L);
        assertThat(LeagueCode.GREEK_SUPER_LEAGUE.getApiFootballLeagueId()).isEqualTo(197L);
        assertThat(LeagueCode.CZECH_LIGA.getApiFootballLeagueId()).isEqualTo(345L);
        assertThat(LeagueCode.DANISH_SUPERLIGA.getApiFootballLeagueId()).isEqualTo(119L);
        assertThat(LeagueCode.ELITESERIEN.getApiFootballLeagueId()).isEqualTo(103L);
        assertThat(LeagueCode.ALLSVENSKAN.getApiFootballLeagueId()).isEqualTo(113L);
        assertThat(LeagueCode.J_LEAGUE.getApiFootballLeagueId()).isEqualTo(98L);

        assertThat(LeagueCode.CHAMPIONS_LEAGUE.getApiFootballLeagueId()).isEqualTo(2L);
        assertThat(LeagueCode.EUROPA_LEAGUE.getApiFootballLeagueId()).isEqualTo(3L);
        assertThat(LeagueCode.CONFERENCE_LEAGUE.getApiFootballLeagueId()).isEqualTo(848L);
        assertThat(LeagueCode.FA_CUP.getApiFootballLeagueId()).isEqualTo(45L);
        assertThat(LeagueCode.EFL_CUP.getApiFootballLeagueId()).isEqualTo(48L);
        assertThat(LeagueCode.WORLD_CUP.getApiFootballLeagueId()).isEqualTo(1L);
    }
}