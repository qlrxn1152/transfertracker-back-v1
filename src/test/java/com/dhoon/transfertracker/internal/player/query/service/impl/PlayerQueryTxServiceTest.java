package com.dhoon.transfertracker.internal.player.query.service.impl;

import com.dhoon.transfertracker.internal.player.domain.Player;
import com.dhoon.transfertracker.internal.player.exception.NotFoundPlayerException;
import com.dhoon.transfertracker.internal.player.query.dto.record.PlayerItemResponse;
import com.dhoon.transfertracker.internal.player.query.dto.response.PlayerItemResponseDto;
import com.dhoon.transfertracker.internal.player.repository.PlayerRepository;
import com.dhoon.transfertracker.internal.team.domain.Team;
import com.dhoon.transfertracker.internal.teamplayer.domain.TeamPlayer;
import com.dhoon.transfertracker.internal.teamplayer.repository.TeamPlayerRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.InOrder;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.BDDMockito.*;

@ExtendWith(MockitoExtension.class)
class PlayerQueryTxServiceTest {

    @Mock
    private PlayerRepository playerRepository;

    @Mock
    private TeamPlayerRepository teamPlayerRepository;

    @InjectMocks
    private PlayerQueryTxService txService;


    @Test
    @DisplayName("소속 팀이 있는 선수는 TeamPlayer 조회만으로 선수 정보를 반환한다")
    void getPlayer_successWithTeam() {

        // given
        Long playerId = 1L;

        Player player = createPlayer(
                playerId,
                "브루노 페르난데스",
                111L
        );

        Team team = mock(Team.class);

        given(team.getDisplayName())
                .willReturn("맨체스터 유나이티드");

        TeamPlayer teamPlayer = TeamPlayer.of(team, player);

        given(teamPlayerRepository.findByPlayerId(playerId))
                .willReturn(Optional.of(teamPlayer));

        // when
        PlayerItemResponse response = txService.getPlayer(playerId);

        // then
        assertThat(response).isNotNull();
        assertThat(response.playerId()).isEqualTo(playerId);
        assertThat(response.playerName()).isEqualTo("브루노 페르난데스");
        assertThat(response.team().teamName()).isEqualTo("맨체스터 유나이티드");
        assertThat(response.playerPhotoUrl()).isEqualTo("https://media.api-sports.io/football/players/111.png");

        verify(teamPlayerRepository).findByPlayerId(playerId);
        verifyNoInteractions(playerRepository);
    }


    @Test
    @DisplayName("소속 팀이 없는 선수는 PlayerRepository에서 조회하여 반환한다")
    void getPlayer_successWithoutTeam() {

        // given
        Long playerId = 1L;

        Player player = createPlayer(
                playerId,
                "Bruno Fernandes",
                111L
        );

        given(teamPlayerRepository.findByPlayerId(playerId))
                .willReturn(Optional.empty());

        given(playerRepository.findById(playerId))
                .willReturn(Optional.of(player));

        // when
        PlayerItemResponse response = txService.getPlayer(playerId);

        // then
        assertThat(response).isNotNull();
        assertThat(response.playerId()).isEqualTo(playerId);
        assertThat(response.playerName()).isEqualTo("Bruno Fernandes");
        assertThat(response.playerPhotoUrl()).isEqualTo("https://media.api-sports.io/football/players/111.png");

        assertThat(response.team()).isNull();

        InOrder inOrder = inOrder(
                teamPlayerRepository,
                playerRepository
        );

        inOrder.verify(teamPlayerRepository).findByPlayerId(playerId);
        inOrder.verify(playerRepository).findById(playerId);

        verifyNoMoreInteractions(
                teamPlayerRepository,
                playerRepository
        );
    }


    @Test
    @DisplayName("TeamPlayer와 Player 모두 존재하지 않으면 예외가 발생한다")
    void getPlayer_notFound() {

        // given
        Long playerId = 999L;

        given(teamPlayerRepository.findByPlayerId(playerId))
                .willReturn(Optional.empty());

        given(playerRepository.findById(playerId))
                .willReturn(Optional.empty());

        // when & then
        assertThatThrownBy(() -> txService.getPlayer(playerId))
                .isExactlyInstanceOf(NotFoundPlayerException.class);

        InOrder inOrder = inOrder(
                teamPlayerRepository,
                playerRepository
        );

        inOrder.verify(teamPlayerRepository)
                .findByPlayerId(playerId);

        inOrder.verify(playerRepository)
                .findById(playerId);

        verifyNoMoreInteractions(
                teamPlayerRepository,
                playerRepository
        );
    }


    private Player createPlayer(
            Long playerId,
            String playerName,
            Long apiFootballId
    ) {

        Player player = mock(Player.class);

        given(player.getId()).willReturn(playerId);
        given(player.getDisplayName()).willReturn(playerName);
        given(player.getApiFootballId()).willReturn(apiFootballId);

        return player;
    }
}