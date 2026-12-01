package com.dhoon.transfertracker.internal.player.query.service.impl;

import com.dhoon.transfertracker.internal.player.domain.Player;
import com.dhoon.transfertracker.internal.player.exception.NotFoundPlayerException;
import com.dhoon.transfertracker.internal.player.query.dto.record.PlayerItemResponse;
import com.dhoon.transfertracker.internal.player.query.dto.record.PlayersResponse;
import com.dhoon.transfertracker.internal.player.repository.PlayerRepository;
import com.dhoon.transfertracker.internal.team.domain.LeagueCode;
import com.dhoon.transfertracker.internal.team.domain.Team;
import com.dhoon.transfertracker.internal.teamplayer.domain.TeamPlayer;
import com.dhoon.transfertracker.internal.teamplayer.repository.TeamPlayerRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.InOrder;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
import org.springframework.data.domain.SliceImpl;

import java.util.List;
import java.util.Optional;
import java.util.Set;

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

        Team team = createTeam(
                10L,
                "맨체스터 유나이티드",
                33L
        );

        TeamPlayer teamPlayer = TeamPlayer.createTeamPlayer(team, player);

        given(teamPlayerRepository.findByPlayerId(playerId))
                .willReturn(Optional.of(teamPlayer));

        // when
        PlayerItemResponse response =
                txService.getPlayer(playerId);

        // then
        assertThat(response.playerId()).isEqualTo(playerId);
        assertThat(response.playerName())
                .isEqualTo("브루노 페르난데스");

        assertThat(response.playerPhotoUrl())
                .isEqualTo(
                        "https://media.api-sports.io/football/players/111.png"
                );

        assertThat(response.team()).isNotNull();
        assertThat(response.team().teamId()).isEqualTo(10L);
        assertThat(response.team().teamName())
                .isEqualTo("맨체스터 유나이티드");

        assertThat(response.team().logoUrl())
                .isEqualTo(
                        "https://media.api-sports.io/football/teams/33.png"
                );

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
        PlayerItemResponse response =
                txService.getPlayer(playerId);

        // then
        assertThat(response.playerId()).isEqualTo(playerId);

        assertThat(response.playerName())
                .isEqualTo("Bruno Fernandes");

        assertThat(response.playerPhotoUrl())
                .isEqualTo(
                        "https://media.api-sports.io/football/players/111.png"
                );

        assertThat(response.team()).isNull();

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


    @Test
    @DisplayName("조회 조건에 해당하는 선수와 소속 팀 정보를 반환한다")
    void getPlayers_success() {

        // given
        Pageable pageable = PageRequest.of(0, 50);

        String keyWord = "Bruno";
        LeagueCode leagueCode = LeagueCode.EPL;
        Long teamId = 10L;

        Player player = createPlayer(
                1L,
                "Bruno Fernandes",
                111L
        );

        Team team = createTeam(
                teamId,
                "맨체스터 유나이티드",
                33L
        );

        TeamPlayer teamPlayer = TeamPlayer.createTeamPlayer(team, player);

        Slice<Player> playerSlice = new SliceImpl<>(
                List.of(player),
                pageable,
                false
        );

        given(playerRepository.findPlayers(keyWord, leagueCode, teamId, pageable)).willReturn(playerSlice);
        given(teamPlayerRepository.findAllByPlayerIds(Set.of(1L))).willReturn(List.of(teamPlayer));

        // when
        PlayersResponse response = txService.getPlayers(pageable, keyWord, leagueCode, teamId);

        // then
        assertThat(response.players()).hasSize(1);

        PlayerItemResponse item = response.players().getFirst();

        assertThat(item.playerId()).isEqualTo(1L);
        assertThat(item.playerName()).isEqualTo("Bruno Fernandes");

        assertThat(item.playerPhotoUrl())
                .isEqualTo(
                        "https://media.api-sports.io/football/players/111.png"
                );

        assertThat(item.team()).isNotNull();
        assertThat(item.team().teamId()).isEqualTo(teamId);

        assertThat(item.team().teamName())
                .isEqualTo("맨체스터 유나이티드");

        assertThat(item.team().logoUrl())
                .isEqualTo(
                        "https://media.api-sports.io/football/teams/33.png"
                );

        assertThat(response.hasNext()).isFalse();
        assertThat(response.hasPrevious()).isFalse();

        InOrder inOrder = inOrder(
                playerRepository,
                teamPlayerRepository
        );

        inOrder.verify(playerRepository).findPlayers(
                keyWord, leagueCode, teamId, pageable
        );

        inOrder.verify(teamPlayerRepository)
                .findAllByPlayerIds(Set.of(1L));

        verifyNoMoreInteractions(
                playerRepository,
                teamPlayerRepository
        );
    }


    @Test
    @DisplayName("소속 팀이 없는 선수도 목록에 포함한다")
    void getPlayers_withoutTeam() {

        // given
        Pageable pageable = PageRequest.of(0, 50);

        Player player = createPlayer(
                1L,
                "Free Agent",
                111L
        );

        Slice<Player> playerSlice = new SliceImpl<>(
                List.of(player),
                pageable,
                false
        );

        given(playerRepository.findPlayers(
                "", null, null, pageable
        )).willReturn(playerSlice);

        given(teamPlayerRepository.findAllByPlayerIds(
                Set.of(1L)
        )).willReturn(List.of());

        // when
        PlayersResponse response =
                txService.getPlayers(pageable, "", null, null);

        // then
        assertThat(response.players()).hasSize(1);

        PlayerItemResponse item = response.players().getFirst();

        assertThat(item.playerId()).isEqualTo(1L);
        assertThat(item.playerName()).isEqualTo("Free Agent");

        assertThat(item.playerPhotoUrl())
                .isEqualTo(
                        "https://media.api-sports.io/football/players/111.png"
                );

        assertThat(item.team()).isNull();

        verify(playerRepository).findPlayers(
                "", null, null, pageable
        );

        verify(teamPlayerRepository)
                .findAllByPlayerIds(Set.of(1L));

        verifyNoMoreInteractions(
                playerRepository,
                teamPlayerRepository
        );
    }


    @Test
    @DisplayName("소속 팀이 있는 선수와 없는 선수가 함께 존재하면 각각 올바르게 변환한다")
    void getPlayers_mixedTeamStatus() {

        // given
        Pageable pageable = PageRequest.of(0, 50);

        Player first = createPlayer(
                1L, "Bruno Fernandes", 111L
        );

        Player second = createPlayer(
                2L, "Free Agent", 222L
        );

        Player third = createPlayer(
                3L, "Mohamed Salah", 333L
        );

        Team manchesterUnited = createTeam(
                10L, "맨체스터 유나이티드", 33L
        );

        Team liverpool = createTeam(
                20L, "리버풀", 40L
        );

        TeamPlayer firstTeamPlayer =
                TeamPlayer.createTeamPlayer(manchesterUnited, first);

        TeamPlayer thirdTeamPlayer =
                TeamPlayer.createTeamPlayer(liverpool, third);

        Slice<Player> playerSlice = new SliceImpl<>(
                List.of(first, second, third),
                pageable,
                false
        );

        given(playerRepository.findPlayers(
                "", null, null, pageable
        )).willReturn(playerSlice);

        given(teamPlayerRepository.findAllByPlayerIds(
                Set.of(1L, 2L, 3L)
        )).willReturn(
                List.of(firstTeamPlayer, thirdTeamPlayer)
        );

        // when
        PlayersResponse response =
                txService.getPlayers(pageable, "", null, null);

        // then
        assertThat(response.players())
                .extracting(PlayerItemResponse::playerId)
                .containsExactly(1L, 2L, 3L);

        assertThat(response.players().get(0).team().teamName())
                .isEqualTo("맨체스터 유나이티드");

        assertThat(response.players().get(1).team())
                .isNull();

        assertThat(response.players().get(2).team().teamName())
                .isEqualTo("리버풀");

        verify(playerRepository).findPlayers(
                "", null, null, pageable
        );

        verify(teamPlayerRepository, times(1))
                .findAllByPlayerIds(Set.of(1L, 2L, 3L));

        verifyNoMoreInteractions(
                playerRepository,
                teamPlayerRepository
        );
    }


    @Test
    @DisplayName("소속 팀 조회 순서가 달라도 선수 조회 순서와 매핑 관계를 유지한다")
    void getPlayers_preservePlayerOrder() {

        // given
        Pageable pageable = PageRequest.of(0, 50);

        Player first = createPlayer(
                1L, "Bruno Fernandes", 111L
        );

        Player second = createPlayer(
                2L, "Mohamed Salah", 222L
        );

        Team firstTeam = createTeam(
                10L, "맨체스터 유나이티드", 33L
        );

        Team secondTeam = createTeam(
                20L, "리버풀", 40L
        );

        TeamPlayer firstTeamPlayer =
                TeamPlayer.createTeamPlayer(firstTeam, first);

        TeamPlayer secondTeamPlayer =
                TeamPlayer.createTeamPlayer(secondTeam, second);

        Slice<Player> playerSlice = new SliceImpl<>(
                List.of(first, second),
                pageable,
                false
        );

        given(playerRepository.findPlayers(
                "", null, null, pageable
        )).willReturn(playerSlice);

        // 선수 조회 순서와 반대 순서로 소속 팀 반환
        given(teamPlayerRepository.findAllByPlayerIds(
                Set.of(1L, 2L)
        )).willReturn(
                List.of(secondTeamPlayer, firstTeamPlayer)
        );

        // when
        PlayersResponse response =
                txService.getPlayers(pageable, "", null, null);

        // then
        assertThat(response.players())
                .extracting(PlayerItemResponse::playerId)
                .containsExactly(1L, 2L);

        assertThat(response.players().get(0).team().teamName())
                .isEqualTo("맨체스터 유나이티드");

        assertThat(response.players().get(1).team().teamName())
                .isEqualTo("리버풀");

        verify(playerRepository).findPlayers(
                "", null, null, pageable
        );

        verify(teamPlayerRepository)
                .findAllByPlayerIds(Set.of(1L, 2L));

        verifyNoMoreInteractions(
                playerRepository,
                teamPlayerRepository
        );
    }


    @Test
    @DisplayName("선수 조회 결과가 비어 있으면 소속 팀을 조회하지 않는다")
    void getPlayers_empty() {

        // given
        Pageable pageable = PageRequest.of(0, 50);

        String keyWord = "UnknownPlayer";

        Slice<Player> playerSlice = new SliceImpl<>(
                List.of(),
                pageable,
                false
        );

        given(playerRepository.findPlayers(
                keyWord, null, null, pageable
        )).willReturn(playerSlice);

        // when
        PlayersResponse response =
                txService.getPlayers(
                        pageable, keyWord, null, null
                );

        // then
        assertThat(response.players()).isEmpty();
        assertThat(response.hasNext()).isFalse();
        assertThat(response.hasPrevious()).isFalse();

        verify(playerRepository).findPlayers(
                keyWord, null, null, pageable
        );

        verifyNoInteractions(teamPlayerRepository);
        verifyNoMoreInteractions(playerRepository);
    }


    @Test
    @DisplayName("빈 페이지라도 이전 페이지 존재 여부를 유지한다")
    void getPlayers_emptyLaterPage() {

        // given
        Pageable pageable = PageRequest.of(10, 50);

        Slice<Player> playerSlice = new SliceImpl<>(
                List.of(),
                pageable,
                false
        );

        given(playerRepository.findPlayers(
                "", null, null, pageable
        )).willReturn(playerSlice);

        // when
        PlayersResponse response =
                txService.getPlayers(pageable, "", null, null);

        // then
        assertThat(response.players()).isEmpty();
        assertThat(response.hasNext()).isFalse();
        assertThat(response.hasPrevious()).isTrue();

        verify(playerRepository).findPlayers(
                "", null, null, pageable
        );

        verifyNoInteractions(teamPlayerRepository);
        verifyNoMoreInteractions(playerRepository);
    }


    @ParameterizedTest
    @CsvSource({
            "0, false, false",
            "0, true, false",
            "1, true, true",
            "1, false, true"
    })
    @DisplayName("선수 목록 변환 이후에도 Slice의 페이지 정보를 유지한다")
    void getPlayers_preservePagination(
            int page,
            boolean hasNext,
            boolean hasPrevious
    ) {

        // given
        Pageable pageable = PageRequest.of(page, 50);

        Player player = createPlayer(
                1L, "Bruno Fernandes", 111L
        );

        Slice<Player> playerSlice = new SliceImpl<>(
                List.of(player),
                pageable,
                hasNext
        );

        given(playerRepository.findPlayers(
                "", null, null, pageable
        )).willReturn(playerSlice);

        given(teamPlayerRepository.findAllByPlayerIds(
                Set.of(1L)
        )).willReturn(List.of());

        // when
        PlayersResponse response =
                txService.getPlayers(pageable, "", null, null);

        // then
        assertThat(response.players()).hasSize(1);
        assertThat(response.hasNext()).isEqualTo(hasNext);
        assertThat(response.hasPrevious()).isEqualTo(hasPrevious);

        verify(playerRepository).findPlayers(
                "", null, null, pageable
        );

        verify(teamPlayerRepository)
                .findAllByPlayerIds(Set.of(1L));
    }


    @Test
    @DisplayName("선수 조회 중 예외가 발생하면 소속 팀을 조회하지 않는다")
    void getPlayers_playerRepositoryFailure() {

        // given
        Pageable pageable = PageRequest.of(0, 50);

        RuntimeException exception =
                new RuntimeException("선수 조회 실패");

        given(playerRepository.findPlayers(
                "", null, null, pageable
        )).willThrow(exception);

        // when & then
        assertThatThrownBy(() ->
                txService.getPlayers(pageable, "", null, null))
                .isSameAs(exception);

        verify(playerRepository).findPlayers(
                "", null, null, pageable
        );

        verifyNoInteractions(teamPlayerRepository);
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


    private Team createTeam(
            Long teamId,
            String teamName,
            Long apiFootballId
    ) {

        Team team = mock(Team.class);

        given(team.getId()).willReturn(teamId);
        given(team.getDisplayName()).willReturn(teamName);
        given(team.getApiFootballId()).willReturn(apiFootballId);

        return team;
    }
}