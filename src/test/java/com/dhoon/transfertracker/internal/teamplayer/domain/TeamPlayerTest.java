package com.dhoon.transfertracker.internal.teamplayer.domain;

import com.dhoon.transfertracker.internal.player.domain.Player;
import com.dhoon.transfertracker.internal.team.domain.Team;
import com.dhoon.transfertracker.internal.teamplayer.exception.InvalidTeamPlayerPlayerException;
import com.dhoon.transfertracker.internal.teamplayer.exception.InvalidTeamPlayerTeamException;
import com.dhoon.transfertracker.internal.teamplayer.exception.NationalTeamAssignmentException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TeamPlayerTest {

    @Test
    @DisplayName("선수와 클럽팀을 통해 TeamPlayer를 생성할 수 있다")
    void createTeamPlayer() {
        // given
        Team team = Team.createTeam("Arsenal", 42L);
        team.updateTeamMetadata("England", false);

        Player player = Player.createPlayer("Saka", 100L);

        // when
        TeamPlayer teamPlayer = TeamPlayer.createTeamPlayer(team, player);

        // then
        assertThat(teamPlayer.getTeam()).isSameAs(team);
        assertThat(teamPlayer.getPlayer()).isSameAs(player);
    }

    @Test
    @DisplayName("Team이 null이면 TeamPlayer를 생성할 수 없다")
    void createWithNullTeam() {
        // given
        Player player = Player.createPlayer("Saka", 100L);

        // when & then
        assertThatThrownBy(() -> TeamPlayer.createTeamPlayer(null, player))
                .isInstanceOf(InvalidTeamPlayerTeamException.class);
    }

    @Test
    @DisplayName("Player가 null이면 TeamPlayer를 생성할 수 없다")
    void createWithNullPlayer() {
        // given
        Team team = Team.createTeam("Arsenal", 42L);

        // when & then
        assertThatThrownBy(() -> TeamPlayer.createTeamPlayer(team, null))
                .isInstanceOf(InvalidTeamPlayerPlayerException.class);
    }

    @Test
    @DisplayName("국가대표팀으로 TeamPlayer를 생성할 수 없다")
    void createWithNationalTeam() {
        // given
        Team nationalTeam = Team.createTeam("England", 10L);
        nationalTeam.updateTeamMetadata("England", true);

        Player player = Player.createPlayer("Saka", 100L);

        // when & then
        assertThatThrownBy(() -> TeamPlayer.createTeamPlayer(nationalTeam, player))
                .isInstanceOf(NationalTeamAssignmentException.class);
    }

    @Test
    @DisplayName("국가대표 여부가 null인 팀은 TeamPlayer를 생성할 수 있다")
    void createWithUnknownNationalStatus() {
        // given
        Team team = Team.createTeam("Arsenal", 42L);
        Player player = Player.createPlayer("Saka", 100L);

        assertThat(team.getNational()).isNull();

        // when
        TeamPlayer teamPlayer = TeamPlayer.createTeamPlayer(team, player);

        // then
        assertThat(teamPlayer.getTeam()).isSameAs(team);
        assertThat(teamPlayer.getPlayer()).isSameAs(player);
    }

    @Test
    @DisplayName("선수의 현재 소속팀을 다른 클럽팀으로 변경할 수 있다")
    void changeTeam() {
        // given
        Team originalTeam = Team.createTeam("Arsenal", 42L);
        originalTeam.updateTeamMetadata("England", false);

        Team newTeam = Team.createTeam("Chelsea", 49L);
        newTeam.updateTeamMetadata("England", false);

        Player player = Player.createPlayer("Saka", 100L);

        TeamPlayer teamPlayer = TeamPlayer.createTeamPlayer(originalTeam, player);

        // when
        teamPlayer.changeTeam(newTeam);

        // then
        assertThat(teamPlayer.getTeam()).isSameAs(newTeam);
        assertThat(teamPlayer.getPlayer()).isSameAs(player);
    }

    @Test
    @DisplayName("동일한 구단으로 소속팀을 변경하면 기존 소속팀을 유지한다")
    void changeToSameTeam() {
        // given
        Team originalTeam = Team.createTeam("Arsenal", 42L);
        Team sameTeam = Team.createTeam("Arsenal", 42L);

        Player player = Player.createPlayer("Saka", 100L);

        TeamPlayer teamPlayer = TeamPlayer.createTeamPlayer(originalTeam, player);

        // when
        teamPlayer.changeTeam(sameTeam);

        // then
        assertThat(teamPlayer.getTeam()).isSameAs(originalTeam);
        assertThat(teamPlayer.getPlayer()).isSameAs(player);
    }

    @Test
    @DisplayName("null로 소속팀을 변경할 수 없으며 기존 소속팀을 유지한다")
    void changeToNullTeam() {
        // given
        Team originalTeam = Team.createTeam("Arsenal", 42L);
        Player player = Player.createPlayer("Saka", 100L);

        TeamPlayer teamPlayer =
                TeamPlayer.createTeamPlayer(originalTeam, player);

        // when & then
        assertThatThrownBy(() -> teamPlayer.changeTeam(null))
                .isInstanceOf(InvalidTeamPlayerTeamException.class);

        assertThat(teamPlayer.getTeam()).isSameAs(originalTeam);
        assertThat(teamPlayer.getPlayer()).isSameAs(player);
    }

    @Test
    @DisplayName("국가대표팀으로 소속팀을 변경할 수 없으며 기존 소속팀을 유지한다")
    void changeToNationalTeam() {
        // given
        Team originalTeam = Team.createTeam("Arsenal", 42L);

        Team nationalTeam = Team.createTeam("England", 10L);
        nationalTeam.updateTeamMetadata("England", true);

        Player player = Player.createPlayer("Saka", 100L);

        TeamPlayer teamPlayer = TeamPlayer.createTeamPlayer(originalTeam, player);

        // when & then
        assertThatThrownBy(() -> teamPlayer.changeTeam(nationalTeam))
                .isInstanceOf(NationalTeamAssignmentException.class);

        assertThat(teamPlayer.getTeam()).isSameAs(originalTeam);
        assertThat(teamPlayer.getPlayer()).isSameAs(player);
    }

    @Test
    @DisplayName("국가대표 여부가 null인 클럽팀으로 소속팀을 변경할 수 있다")
    void changeToUnknownNationalStatusTeam() {
        // given
        Team originalTeam = Team.createTeam("Arsenal", 42L);
        originalTeam.updateTeamMetadata("England", false);

        Team newTeam = Team.createTeam("Chelsea", 49L);

        Player player = Player.createPlayer("Saka", 100L);

        TeamPlayer teamPlayer = TeamPlayer.createTeamPlayer(originalTeam, player);

        assertThat(newTeam.getNational()).isNull();

        // when
        teamPlayer.changeTeam(newTeam);

        // then
        assertThat(teamPlayer.getTeam()).isSameAs(newTeam);
        assertThat(teamPlayer.getPlayer()).isSameAs(player);
    }
}