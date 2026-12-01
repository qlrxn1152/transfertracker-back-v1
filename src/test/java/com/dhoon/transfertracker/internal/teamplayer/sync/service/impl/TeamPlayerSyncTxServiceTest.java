package com.dhoon.transfertracker.internal.teamplayer.sync.service.impl;

import com.dhoon.transfertracker.internal.player.domain.Player;
import com.dhoon.transfertracker.internal.player.repository.PlayerRepository;
import com.dhoon.transfertracker.internal.player.sync.dto.PlayerSyncData;
import com.dhoon.transfertracker.internal.team.domain.Team;
import com.dhoon.transfertracker.internal.team.repository.TeamRepository;
import com.dhoon.transfertracker.internal.team.sync.dto.record.TeamSyncData;
import com.dhoon.transfertracker.internal.teamplayer.domain.TeamPlayer;
import com.dhoon.transfertracker.internal.teamplayer.exception.NationalTeamAssignmentException;
import com.dhoon.transfertracker.internal.teamplayer.repository.TeamPlayerRepository;
import com.dhoon.transfertracker.internal.teamplayer.sync.dto.record.TeamPlayerSaveResponse;
import com.dhoon.transfertracker.internal.teamplayer.sync.dto.record.TeamPlayersSaveResponse;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.BDDMockito.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TeamPlayerSyncTxServiceTest {

    @Mock
    private TeamPlayerRepository teamPlayerRepository;

    @Mock
    private TeamRepository teamRepository;

    @Mock
    private PlayerRepository playerRepository;

    @InjectMocks
    private TeamPlayerSyncTxService txService;


    // =========================================
    // 신규 팀 및 신규 선수
    // =========================================

    @Test
    @DisplayName("존재하지 않는 팀과 선수를 생성하고 소속팀을 등록한다")
    void saveTeamPlayers_newTeamAndNewPlayer() {

        // given
        TeamSyncData teamSyncData = new TeamSyncData(42L, "Arsenal");
        PlayerSyncData playerSyncData = new PlayerSyncData(100L, "Saka");

        given(teamRepository.findByApiFootballId(42L))
                .willReturn(Optional.empty());

        given(teamRepository.save(any(Team.class)))
                .willAnswer(invocation -> {
                    Team team = invocation.getArgument(0);
                    ReflectionTestUtils.setField(team, "id", 1L);
                    return team;
                });

        given(playerRepository.findByApiFootballId(100L))
                .willReturn(Optional.empty());

        given(playerRepository.save(any(Player.class)))
                .willAnswer(invocation -> {
                    Player player = invocation.getArgument(0);
                    ReflectionTestUtils.setField(player, "id", 10L);
                    return player;
                });

        given(teamPlayerRepository.findByPlayerId(10L))
                .willReturn(Optional.empty());

        given(teamPlayerRepository.save(any(TeamPlayer.class)))
                .willAnswer(invocation -> {
                    TeamPlayer teamPlayer = invocation.getArgument(0);
                    ReflectionTestUtils.setField(teamPlayer, "id", 100L);
                    return teamPlayer;
                });

        // when
        TeamPlayersSaveResponse response =
                txService.saveTeamPlayers(
                        teamSyncData,
                        List.of(playerSyncData)
                );

        // then
        assertThat(response).isNotNull();

        verify(teamRepository).findByApiFootballId(42L);
        verify(teamRepository).save(argThat(team ->
                team.getApiFootballId().equals(42L)
                        && team.getTeamName().equals("Arsenal")
        ));

        verify(playerRepository).findByApiFootballId(100L);
        verify(playerRepository).save(argThat(player ->
                player.getApiFootballId().equals(100L)
                        && player.getPlayerName().equals("Saka")
        ));

        verify(teamPlayerRepository).findByPlayerId(10L);

        verify(teamPlayerRepository).save(argThat(teamPlayer ->
                teamPlayer.getTeam().getId().equals(1L)
                        && teamPlayer.getPlayer().getId().equals(10L)
        ));
    }


    // =========================================
    // 기존 팀 및 신규 선수
    // =========================================

    @Test
    @DisplayName("기존 팀이 존재하면 팀을 새로 생성하지 않고 선수를 등록한다")
    void saveTeamPlayers_existingTeamAndNewPlayer() {

        // given
        Team team = createTeam(1L, 42L, "Arsenal");
        TeamSyncData teamSyncData = new TeamSyncData(42L, "Arsenal");

        PlayerSyncData playerSyncData = new PlayerSyncData(100L, "Saka");

        given(teamRepository.findByApiFootballId(42L))
                .willReturn(Optional.of(team));

        given(playerRepository.findByApiFootballId(100L))
                .willReturn(Optional.empty());

        given(playerRepository.save(any(Player.class)))
                .willAnswer(invocation -> {
                    Player player = invocation.getArgument(0);
                    ReflectionTestUtils.setField(player, "id", 10L);
                    return player;
                });

        given(teamPlayerRepository.findByPlayerId(10L))
                .willReturn(Optional.empty());

        given(teamPlayerRepository.save(any(TeamPlayer.class)))
                .willAnswer(invocation -> {
                    TeamPlayer teamPlayer = invocation.getArgument(0);
                    ReflectionTestUtils.setField(teamPlayer, "id", 100L);
                    return teamPlayer;
                });

        // when
        TeamPlayersSaveResponse response =
                txService.saveTeamPlayers(
                        teamSyncData,
                        List.of(playerSyncData)
                );

        // then
        assertThat(response).isNotNull();

        verify(teamRepository, never()).save(any(Team.class));
        verify(playerRepository).save(any(Player.class));

        verify(teamPlayerRepository).save(argThat(teamPlayer ->
                teamPlayer.getTeam() == team
                        && teamPlayer.getPlayer().getId().equals(10L)
        ));
    }


    // =========================================
    // 신규 소속 등록
    // =========================================

    @Test
    @DisplayName("소속팀이 없는 기존 선수에게 새로운 소속팀을 등록한다")
    void saveTeamPlayers_existingPlayerWithoutTeam() {

        // given
        Team team = createTeam(1L, 42L, "Arsenal");
        Player player = createPlayer(10L, 100L, "Saka");

        TeamSyncData teamSyncData = new TeamSyncData(42L, "Arsenal");
        PlayerSyncData playerSyncData = new PlayerSyncData(100L, "Saka");

        given(teamRepository.findByApiFootballId(42L))
                .willReturn(Optional.of(team));

        given(playerRepository.findByApiFootballId(100L))
                .willReturn(Optional.of(player));

        given(teamPlayerRepository.findByPlayerId(10L))
                .willReturn(Optional.empty());

        given(teamPlayerRepository.save(any(TeamPlayer.class)))
                .willAnswer(invocation -> {
                    TeamPlayer teamPlayer = invocation.getArgument(0);
                    ReflectionTestUtils.setField(teamPlayer, "id", 100L);
                    return teamPlayer;
                });

        // when
        TeamPlayersSaveResponse response =
                txService.saveTeamPlayers(
                        teamSyncData,
                        List.of(playerSyncData)
                );

        // then
        assertThat(response).isNotNull();

        verify(teamRepository, never()).save(any(Team.class));
        verify(playerRepository, never()).save(any(Player.class));

        verify(teamPlayerRepository).save(argThat(teamPlayer ->
                teamPlayer.getTeam() == team
                        && teamPlayer.getPlayer() == player
        ));
    }


    // =========================================
    // 동일 소속팀 동기화
    // =========================================

    @Test
    @DisplayName("이미 동일한 팀에 소속된 선수는 기존 TeamPlayer를 유지한다")
    void saveTeamPlayers_sameTeam() {

        // given
        Team team = createTeam(1L, 42L, "Arsenal");
        Player player = createPlayer(10L, 100L, "Saka");

        TeamPlayer teamPlayer = createTeamPlayer(100L, team, player);

        given(teamRepository.findByApiFootballId(42L))
                .willReturn(Optional.of(team));

        given(playerRepository.findByApiFootballId(100L))
                .willReturn(Optional.of(player));

        given(teamPlayerRepository.findByPlayerId(10L))
                .willReturn(Optional.of(teamPlayer));

        TeamPlayersSaveResponse expected =
                TeamPlayersSaveResponse.create(
                        List.of(
                                TeamPlayerSaveResponse.create(teamPlayer)
                        )
                );

        // when
        TeamPlayersSaveResponse response =
                txService.saveTeamPlayers(
                        new TeamSyncData(42L, "Arsenal"),
                        List.of(new PlayerSyncData(100L, "Saka"))
                );

        // then
        assertThat(response).isEqualTo(expected);

        assertThat(teamPlayer.getTeam()).isSameAs(team);
        assertThat(teamPlayer.getPlayer()).isSameAs(player);
        assertThat(teamPlayer.getId()).isEqualTo(100L);

        verify(teamRepository, never()).save(any(Team.class));
        verify(playerRepository, never()).save(any(Player.class));
        verify(teamPlayerRepository, never()).save(any(TeamPlayer.class));
    }


    // =========================================
    // 다른 소속팀으로 변경
    // =========================================

    @Test
    @DisplayName("선수가 다른 팀으로 이적하면 기존 TeamPlayer의 소속팀을 변경한다")
    void saveTeamPlayers_changeTeam() {

        // given
        Team originalTeam = createTeam(1L, 42L, "Arsenal");
        Team newTeam = createTeam(2L, 49L, "Chelsea");

        Player player = createPlayer(10L, 100L, "Saka");

        TeamPlayer teamPlayer = createTeamPlayer(100L, originalTeam, player);

        given(teamRepository.findByApiFootballId(49L))
                .willReturn(Optional.of(newTeam));

        given(playerRepository.findByApiFootballId(100L))
                .willReturn(Optional.of(player));

        given(teamPlayerRepository.findByPlayerId(10L))
                .willReturn(Optional.of(teamPlayer));

        // when
        TeamPlayersSaveResponse response =
                txService.saveTeamPlayers(
                        new TeamSyncData(49L, "Chelsea"),
                        List.of(new PlayerSyncData(100L, "Saka"))
                );

        // then
        assertThat(teamPlayer.getTeam()).isSameAs(newTeam);
        assertThat(teamPlayer.getPlayer()).isSameAs(player);
        assertThat(teamPlayer.getId()).isEqualTo(100L);

        assertThat(response).isEqualTo(
                TeamPlayersSaveResponse.create(
                        List.of(
                                TeamPlayerSaveResponse.create(teamPlayer)
                        )
                )
        );

        verify(teamRepository, never()).save(any(Team.class));
        verify(playerRepository, never()).save(any(Player.class));

        verify(teamPlayerRepository, never()).save(any(TeamPlayer.class));
    }


    // =========================================
    // 여러 선수 동기화
    // =========================================

    @Test
    @DisplayName("여러 선수를 동기화할 때 팀을 한 번만 조회한다")
    void saveTeamPlayers_multiplePlayers() {

        // given
        Team team = createTeam(1L, 42L, "Arsenal");

        Player player1 = createPlayer(10L, 100L, "Saka");
        Player player2 = createPlayer(20L, 200L, "Rice");
        Player player3 = createPlayer(30L, 300L, "White");

        TeamPlayer teamPlayer1 = createTeamPlayer(101L, team, player1);
        TeamPlayer teamPlayer2 = createTeamPlayer(102L, team, player2);
        TeamPlayer teamPlayer3 = createTeamPlayer(103L, team, player3);

        given(teamRepository.findByApiFootballId(42L))
                .willReturn(Optional.of(team));

        given(playerRepository.findByApiFootballId(100L))
                .willReturn(Optional.of(player1));

        given(playerRepository.findByApiFootballId(200L))
                .willReturn(Optional.of(player2));

        given(playerRepository.findByApiFootballId(300L))
                .willReturn(Optional.of(player3));

        given(teamPlayerRepository.findByPlayerId(10L))
                .willReturn(Optional.of(teamPlayer1));

        given(teamPlayerRepository.findByPlayerId(20L))
                .willReturn(Optional.of(teamPlayer2));

        given(teamPlayerRepository.findByPlayerId(30L))
                .willReturn(Optional.of(teamPlayer3));

        TeamPlayersSaveResponse expected =
                TeamPlayersSaveResponse.create(
                        List.of(
                                TeamPlayerSaveResponse.create(teamPlayer1),
                                TeamPlayerSaveResponse.create(teamPlayer2),
                                TeamPlayerSaveResponse.create(teamPlayer3)
                        )
                );

        // when
        TeamPlayersSaveResponse response =
                txService.saveTeamPlayers(
                        new TeamSyncData(42L, "Arsenal"),
                        List.of(
                                new PlayerSyncData(100L, "Saka"),
                                new PlayerSyncData(200L, "Rice"),
                                new PlayerSyncData(300L, "White")
                        )
                );

        // then
        assertThat(response).isEqualTo(expected);

        verify(teamRepository, times(1))
                .findByApiFootballId(42L);

        verify(playerRepository).findByApiFootballId(100L);
        verify(playerRepository).findByApiFootballId(200L);
        verify(playerRepository).findByApiFootballId(300L);

        verify(teamPlayerRepository).findByPlayerId(10L);
        verify(teamPlayerRepository).findByPlayerId(20L);
        verify(teamPlayerRepository).findByPlayerId(30L);

        verify(teamPlayerRepository, never())
                .save(any(TeamPlayer.class));
    }


    // =========================================
    // 국가대표팀 검증
    // =========================================

    @Test
    @DisplayName("국가대표팀은 선수의 소속 클럽으로 동기화할 수 없다")
    void saveTeamPlayers_nationalTeam() {

        // given
        Team nationalTeam = createTeam(1L, 10L, "England");
        nationalTeam.updateTeamMetadata("England", true);

        given(teamRepository.findByApiFootballId(10L))
                .willReturn(Optional.of(nationalTeam));

        // when & then
        assertThatThrownBy(() ->
                txService.saveTeamPlayers(
                        new TeamSyncData(10L, "England"),
                        List.of(
                                new PlayerSyncData(100L, "Saka")
                        )
                )
        ).isInstanceOf(NationalTeamAssignmentException.class);

        verify(teamRepository).findByApiFootballId(10L);

        verifyNoInteractions(playerRepository);
        verifyNoInteractions(teamPlayerRepository);
    }


    // =========================================
    // Alias 등록 검증
    // =========================================

    @Test
    @DisplayName("기존 팀의 영문명과 한글명 및 외부 API 이름을 Alias로 등록한다")
    void saveTeamPlayers_registerTeamAliases() {

        // given
        Team team =
                createTeam(1L, 42L, "Arsenal");

        team.assignKoTeamName("아스널");

        Player player =
                createPlayer(10L, 100L, "Saka");

        TeamPlayer teamPlayer =
                createTeamPlayer(100L, team, player);

        given(teamRepository.findByApiFootballId(42L))
                .willReturn(Optional.of(team));

        given(playerRepository.findByApiFootballId(100L))
                .willReturn(Optional.of(player));

        given(teamPlayerRepository.findByPlayerId(10L))
                .willReturn(Optional.of(teamPlayer));

        // when
        txService.saveTeamPlayers(
                new TeamSyncData(42L, "Arsenal FC"),
                List.of(new PlayerSyncData(100L, "Saka"))
        );

        // then
        verify(teamRepository).registerAliases(
                team,
                "Arsenal",
                "아스널",
                "Arsenal FC"
        );

        assertThat(team.getTeamName()).isEqualTo("Arsenal");
        assertThat(team.getTeamNameKo()).isEqualTo("아스널");
    }


    @Test
    @DisplayName("기존 선수의 영문명과 한글명 및 외부 API 이름을 Alias로 등록한다")
    void saveTeamPlayers_registerPlayerAliases() {

        // given
        Team team =
                createTeam(1L, 42L, "Arsenal");

        Player player =
                createPlayer(10L, 100L, "Bukayo Saka");

        player.assignKoPlayerName("부카요 사카");

        TeamPlayer teamPlayer =
                createTeamPlayer(100L, team, player);

        given(teamRepository.findByApiFootballId(42L))
                .willReturn(Optional.of(team));

        given(playerRepository.findByApiFootballId(100L))
                .willReturn(Optional.of(player));

        given(teamPlayerRepository.findByPlayerId(10L))
                .willReturn(Optional.of(teamPlayer));

        // when
        txService.saveTeamPlayers(
                new TeamSyncData(42L, "Arsenal"),
                List.of(new PlayerSyncData(100L, "B. Saka"))
        );

        // then
        verify(playerRepository).registerAliases(
                player,
                "Bukayo Saka",
                "부카요 사카",
                "B. Saka"
        );

        assertThat(player.getPlayerName())
                .isEqualTo("Bukayo Saka");

        assertThat(player.getPlayerNameKo())
                .isEqualTo("부카요 사카");
    }


    // =========================================
    // Test Fixture
    // =========================================

    private Team createTeam(
            Long id,
            Long apiFootballId,
            String teamName
    ) {
        Team team =
                Team.createTeam(teamName, apiFootballId);

        ReflectionTestUtils.setField(team, "id", id);

        return team;
    }


    private Player createPlayer(
            Long id,
            Long apiFootballId,
            String playerName
    ) {
        Player player =
                Player.createPlayer(playerName, apiFootballId);

        ReflectionTestUtils.setField(player, "id", id);

        return player;
    }


    private TeamPlayer createTeamPlayer(
            Long id,
            Team team,
            Player player
    ) {
        TeamPlayer teamPlayer =
                TeamPlayer.createTeamPlayer(team, player);

        ReflectionTestUtils.setField(teamPlayer, "id", id);

        return teamPlayer;
    }
}