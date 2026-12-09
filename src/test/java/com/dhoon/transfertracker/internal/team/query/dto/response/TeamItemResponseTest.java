package com.dhoon.transfertracker.internal.team.query.dto.response;

import com.dhoon.transfertracker.internal.team.domain.LeagueCode;
import com.dhoon.transfertracker.internal.team.domain.Team;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import static org.assertj.core.api.Assertions.assertThat;

class TeamItemResponseTest {

    @Test
    @DisplayName("Team 엔티티를 TeamItemResponse로 변환한다.")
    void of() {
        // given
        Team team = Team.createTeam("Arsenal", 42L);
        ReflectionTestUtils.setField(team, "id", 1L);

        team.assignKoTeamName("아스널");
        team.assignTeamLeague(LeagueCode.EPL);

        // when
        TeamItemResponse response = TeamItemResponse.of(team);

        // then
        assertThat(response.teamId()).isEqualTo(1L);
        assertThat(response.teamName()).isEqualTo("아스널");
        assertThat(response.logoUrl()).isEqualTo("https://media.api-sports.io/football/teams/42.png");
        assertThat(response.leagueCode()).isEqualTo(LeagueCode.EPL);
    }

    @Test
    @DisplayName("한국어 팀 이름이 없으면 영문 팀 이름을 반환한다.")
    void of_withoutKoTeamName() {
        // given
        Team team = Team.createTeam("Arsenal", 42L);

        // when
        TeamItemResponse response = TeamItemResponse.of(team);

        // then
        assertThat(response.teamName()).isEqualTo("Arsenal");
    }

    @Test
    @DisplayName("리그가 할당되지 않은 팀은 leagueCode를 null로 반환한다.")
    void of_withoutLeagueCode() {
        // given
        Team team = Team.createTeam("Arsenal", 42L);

        // when
        TeamItemResponse response = TeamItemResponse.of(team);

        // then
        assertThat(response.leagueCode()).isNull();
    }

    @Test
    @DisplayName("팀 로고 URL은 내부 PK가 아닌 API Football ID를 사용한다.")
    void of_logoUrlUsesApiFootballId() {
        // given
        Team team = Team.createTeam("Arsenal", 42L);
        ReflectionTestUtils.setField(team, "id", 100L);

        // when
        TeamItemResponse response = TeamItemResponse.of(team);

        // then
        assertThat(response.teamId()).isEqualTo(100L);
        assertThat(response.logoUrl())
                .isEqualTo("https://media.api-sports.io/football/teams/42.png");
    }
}