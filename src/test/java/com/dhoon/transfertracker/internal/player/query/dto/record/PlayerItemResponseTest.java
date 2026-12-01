package com.dhoon.transfertracker.internal.player.query.dto.record;

import com.dhoon.transfertracker.internal.player.domain.Player;
import com.dhoon.transfertracker.internal.team.domain.Team;
import com.dhoon.transfertracker.internal.teamplayer.domain.TeamPlayer;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import static org.assertj.core.api.Assertions.*;

class PlayerItemResponseTest {

    @Test
    @DisplayName("소속 팀이 있는 선수의 선수 정보와 팀 정보를 반환한다")
    void fromTeamPlayer_success() {

        // given
        Player player = createPlayer(1L, "Bukayo Saka", 100L);
        Team team = createTeam(10L, "Arsenal", 42L);

        TeamPlayer teamPlayer = TeamPlayer.createTeamPlayer(team, player);

        // when
        PlayerItemResponse response =
                PlayerItemResponse.fromTeamPlayer(teamPlayer);

        // then
        assertThat(response.playerId()).isEqualTo(1L);
        assertThat(response.playerName()).isEqualTo("Bukayo Saka");
        assertThat(response.playerPhotoUrl()).isEqualTo("https://media.api-sports.io/football/players/100.png");

        assertThat(response.team()).isNotNull();
        assertThat(response.team().teamId()).isEqualTo(10L);
        assertThat(response.team().teamName()).isEqualTo("Arsenal");
        assertThat(response.team().logoUrl()).isEqualTo("https://media.api-sports.io/football/teams/42.png");
    }


    @Test
    @DisplayName("소속 팀 정보가 없는 선수의 팀 정보는 null로 반환한다")
    void fromPlayer_success() {
        // given
        Player player = createPlayer(1L, "Free Agent", 200L);

        // when
        PlayerItemResponse response = PlayerItemResponse.fromPlayer(player);

        // then
        assertThat(response.playerId()).isEqualTo(1L);
        assertThat(response.playerName()).isEqualTo("Free Agent");
        assertThat(response.playerPhotoUrl()).isEqualTo("https://media.api-sports.io/football/players/200.png");

        assertThat(response.team()).isNull();
    }


    @Test
    @DisplayName("선수와 팀의 한국어 이름이 존재하면 한국어 이름을 반환한다")
    void fromTeamPlayer_withKoreanName() {
        // given
        Player player = createPlayer(1L, "Bukayo Saka", 100L);
        player.assignKoPlayerName("부카요 사카");

        Team team = createTeam(10L, "Arsenal", 42L);
        team.assignKoTeamName("아스널");

        TeamPlayer teamPlayer = TeamPlayer.createTeamPlayer(team, player);

        // when
        PlayerItemResponse response = PlayerItemResponse.fromTeamPlayer(teamPlayer);

        // then
        assertThat(response.playerName()).isEqualTo("부카요 사카");

        assertThat(response.team()).isNotNull();
        assertThat(response.team().teamName()).isEqualTo("아스널");
    }


    @Test
    @DisplayName("소속 팀 정보가 없는 선수도 한국어 이름이 존재하면 한국어 이름을 반환한다")
    void fromPlayer_withKoreanName() {

        // given
        Player player = createPlayer(1L, "Bukayo Saka", 100L);
        player.assignKoPlayerName("부카요 사카");

        // when
        PlayerItemResponse response = PlayerItemResponse.fromPlayer(player);

        // then
        assertThat(response.playerName()).isEqualTo("부카요 사카");
        assertThat(response.team()).isNull();
    }


    // ================================================
    // Test Fixture
    // ================================================

    private Player createPlayer(
            Long playerId,
            String playerName,
            Long apiFootballId
    ) {
        Player player = Player.createPlayer(
                playerName,
                apiFootballId
        );

        ReflectionTestUtils.setField(player, "id", playerId);

        return player;
    }


    private Team createTeam(
            Long teamId,
            String teamName,
            Long apiFootballId
    ) {
        Team team = Team.createTeam(
                teamName,
                apiFootballId
        );

        ReflectionTestUtils.setField(team, "id", teamId);

        return team;
    }
}