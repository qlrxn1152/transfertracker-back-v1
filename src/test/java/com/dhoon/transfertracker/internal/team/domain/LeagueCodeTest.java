package com.dhoon.transfertracker.internal.team.domain;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class LeagueCodeTest {

    @Test
    void 확장_리그의_수집_코드는_동일한_정식_리그_코드로_변환된다() {

        assertThat(LeagueCode.fromCollectionLeague(TeamCollectionLeague.EREDIVISIE))
                .contains(LeagueCode.EREDIVISIE);
        assertThat(LeagueCode.fromCollectionLeague(TeamCollectionLeague.J_LEAGUE))
                .contains(LeagueCode.J_LEAGUE);
    }

    @Test
    void 확장_국내_리그는_팀_리그로_사용한다() {

        assertThat(LeagueCode.EREDIVISIE.isDomesticLeague()).isTrue();
        assertThat(LeagueCode.J_LEAGUE.isDomesticLeague()).isTrue();
        assertThat(LeagueCode.CHAMPIONS_LEAGUE.isDomesticLeague()).isFalse();
    }

    @Test
    void 확장_리그는_기존_자동_동기화_대상에_추가하지_않는다() {

        assertThat(LeagueCode.automaticSyncTargets().toList())
                .doesNotContain(LeagueCode.EREDIVISIE, LeagueCode.J_LEAGUE)
                .contains(LeagueCode.EPL, LeagueCode.CHAMPIONS_LEAGUE);
    }

    @Test
    void 리그_코드와_API_Football_ID_계약을_유지한다() {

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
        assertThat(LeagueCode.CHAMPIONS_LEAGUE.getApiFootballLeagueId()).isEqualTo(2L);
        assertThat(LeagueCode.EUROPA_LEAGUE.getApiFootballLeagueId()).isEqualTo(3L);
        assertThat(LeagueCode.CONFERENCE_LEAGUE.getApiFootballLeagueId()).isEqualTo(848L);
        assertThat(LeagueCode.FA_CUP.getApiFootballLeagueId()).isEqualTo(45L);
        assertThat(LeagueCode.EFL_CUP.getApiFootballLeagueId()).isEqualTo(48L);
        assertThat(LeagueCode.WORLD_CUP.getApiFootballLeagueId()).isEqualTo(1L);
    }
}
