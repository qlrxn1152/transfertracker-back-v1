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
}
