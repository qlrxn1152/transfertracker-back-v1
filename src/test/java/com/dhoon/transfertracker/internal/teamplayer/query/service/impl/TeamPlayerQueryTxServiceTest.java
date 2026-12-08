package com.dhoon.transfertracker.internal.teamplayer.query.service.impl;

import com.dhoon.transfertracker.internal.player.domain.Player;
import com.dhoon.transfertracker.internal.team.domain.Team;
import com.dhoon.transfertracker.internal.team.exception.NotFoundTeamException;
import com.dhoon.transfertracker.internal.team.repository.TeamRepository;
import com.dhoon.transfertracker.internal.teamplayer.domain.TeamPlayer;
import com.dhoon.transfertracker.internal.teamplayer.query.dto.response.TeamPlayerItemResponse;
import com.dhoon.transfertracker.internal.teamplayer.query.dto.response.TeamPlayersResponse;
import com.dhoon.transfertracker.internal.teamplayer.repository.TeamPlayerRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TeamPlayerQueryTxServiceTest {

    @Mock
    private TeamPlayerRepository teamPlayerRepository;

    @Mock
    private TeamRepository teamRepository;

    @InjectMocks
    private TeamPlayerQueryTxService teamPlayerQueryTxService;

    @Test
    @DisplayName("팀에 소속된 선수 목록을 조회할 수 있다")
    void getTeamPlayers() {
        // given
        Long teamId = 1L;

        Team team = Team.createTeam("Arsenal", 42L);

        Player player1 = Player.createPlayer("Saka", 100L);
        player1.assignKoPlayerName("사카");
        ReflectionTestUtils.setField(player1, "id", 1L);

        Player player2 = Player.createPlayer("Rice", 200L);
        player2.assignKoPlayerName("라이스");
        ReflectionTestUtils.setField(player2, "id", 2L);

        TeamPlayer teamPlayer1 = TeamPlayer.createTeamPlayer(team, player1);
        TeamPlayer teamPlayer2 = TeamPlayer.createTeamPlayer(team, player2);

        when(teamRepository.existsById(teamId))
                .thenReturn(true);

        when(teamPlayerRepository.findAllByTeamIdWithPlayer(teamId))
                .thenReturn(List.of(teamPlayer1, teamPlayer2));

        // when
        TeamPlayersResponse response = teamPlayerQueryTxService.getTeamPlayers(teamId);

        // then
        assertThat(response.teamPlayerCount()).isEqualTo(2);
        assertThat(response.teamPlayers()).hasSize(2);

        assertThat(response.teamPlayers()).containsExactly(
                new TeamPlayerItemResponse(
                        1L,
                        "사카",
                        "https://media.api-sports.io/football/players/100.png"
                ),
                new TeamPlayerItemResponse(
                        2L,
                        "라이스",
                        "https://media.api-sports.io/football/players/200.png"
                )
        );

        verify(teamRepository).existsById(teamId);
        verify(teamPlayerRepository).findAllByTeamIdWithPlayer(teamId);
    }

    @Test
    @DisplayName("등록된 선수가 없는 팀은 빈 선수 목록을 반환한다")
    void getTeamPlayersWithEmptyPlayers() {
        // given
        Long teamId = 1L;

        when(teamRepository.existsById(teamId))
                .thenReturn(true);

        when(teamPlayerRepository.findAllByTeamIdWithPlayer(teamId))
                .thenReturn(List.of());

        // when
        TeamPlayersResponse response = teamPlayerQueryTxService.getTeamPlayers(teamId);

        // then
        assertThat(response.teamPlayers()).isEmpty();
        assertThat(response.teamPlayerCount()).isZero();

        verify(teamRepository).existsById(teamId);
        verify(teamPlayerRepository).findAllByTeamIdWithPlayer(teamId);
    }

    @Test
    @DisplayName("존재하지 않는 팀을 조회하면 예외가 발생한다")
    void getTeamPlayersWithNotFoundTeam() {
        // given
        Long teamId = 999L;

        when(teamRepository.existsById(teamId))
                .thenReturn(false);

        // when & then
        assertThatThrownBy(() -> teamPlayerQueryTxService.getTeamPlayers(teamId))
                .isInstanceOf(NotFoundTeamException.class);

        verify(teamRepository).existsById(teamId);
        verifyNoInteractions(teamPlayerRepository);
    }

    @Test
    @DisplayName("한글 이름이 등록된 선수는 한글 이름으로 반환한다")
    void getTeamPlayersWithKoreanName() {
        // given
        Long teamId = 1L;

        Team team = Team.createTeam("Arsenal", 42L);

        Player player = Player.createPlayer("Saka", 100L);
        player.assignKoPlayerName("사카");
        ReflectionTestUtils.setField(player, "id", 1L);

        TeamPlayer teamPlayer =
                TeamPlayer.createTeamPlayer(team, player);

        when(teamRepository.existsById(teamId))
                .thenReturn(true);

        when(teamPlayerRepository.findAllByTeamIdWithPlayer(teamId))
                .thenReturn(List.of(teamPlayer));

        // when
        TeamPlayersResponse response = teamPlayerQueryTxService.getTeamPlayers(teamId);

        // then
        assertThat(response.teamPlayers())
                .extracting(TeamPlayerItemResponse::playerName)
                .containsExactly("사카");
    }

    @Test
    @DisplayName("한글 이름이 등록되지 않은 선수는 영문 이름으로 반환한다")
    void getTeamPlayersWithEnglishName() {
        // given
        Long teamId = 1L;

        Team team = Team.createTeam("Arsenal", 42L);

        Player player = Player.createPlayer("Saka", 100L);
        ReflectionTestUtils.setField(player, "id", 1L);

        TeamPlayer teamPlayer = TeamPlayer.createTeamPlayer(team, player);

        when(teamRepository.existsById(teamId))
                .thenReturn(true);

        when(teamPlayerRepository.findAllByTeamIdWithPlayer(teamId))
                .thenReturn(List.of(teamPlayer));

        // when
        TeamPlayersResponse response = teamPlayerQueryTxService.getTeamPlayers(teamId);

        // then
        assertThat(response.teamPlayers())
                .extracting(TeamPlayerItemResponse::playerName)
                .containsExactly("Saka");
    }

    @Test
    @DisplayName("Repository에서 조회한 선수 목록의 순서를 유지한다")
    void getTeamPlayersPreservesOrder() {
        // given
        Long teamId = 1L;

        Team team = Team.createTeam("Arsenal", 42L);

        Player player1 = Player.createPlayer("Rice", 100L);
        player1.assignKoPlayerName("라이스");

        Player player2 = Player.createPlayer("Saka", 200L);
        player2.assignKoPlayerName("사카");

        Player player3 = Player.createPlayer("Odegaard", 300L);
        player3.assignKoPlayerName("외데고르");

        List<TeamPlayer> teamPlayers = List.of(
                TeamPlayer.createTeamPlayer(team, player1),
                TeamPlayer.createTeamPlayer(team, player2),
                TeamPlayer.createTeamPlayer(team, player3)
        );

        when(teamRepository.existsById(teamId))
                .thenReturn(true);

        when(teamPlayerRepository.findAllByTeamIdWithPlayer(teamId))
                .thenReturn(teamPlayers);

        // when
        TeamPlayersResponse response = teamPlayerQueryTxService.getTeamPlayers(teamId);

        // then
        assertThat(response.teamPlayers())
                .extracting(TeamPlayerItemResponse::playerName)
                .containsExactly("라이스", "사카", "외데고르");

        assertThat(response.teamPlayerCount()).isEqualTo(3);
    }



}