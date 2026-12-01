package com.dhoon.transfertracker.internal.teamplayer.query.service.impl;

import com.dhoon.transfertracker.internal.team.exception.InvalidTeamIdException;
import com.dhoon.transfertracker.internal.team.exception.NotFoundTeamException;
import com.dhoon.transfertracker.internal.teamplayer.query.dto.record.TeamPlayerItemResponse;
import com.dhoon.transfertracker.internal.teamplayer.query.dto.record.TeamPlayersResponse;
import com.dhoon.transfertracker.internal.teamplayer.query.service.TeamPlayerService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.BDDMockito.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TeamPlayerQueryOrchestrationServiceTest {

    @Mock
    private TeamPlayerService teamPlayerTxService;

    @InjectMocks
    private TeamPlayerQueryOrchestrationService orchService;

    @Test
    @DisplayName("유효한 팀 ID를 전달하면 소속 선수 목록을 반환한다")
    void getTeamPlayers_success() {
        // given
        Long teamId = 1L;

        TeamPlayersResponse expected = TeamPlayersResponse.create(
                List.of(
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
                )
        );

        given(teamPlayerTxService.getTeamPlayers(teamId))
                .willReturn(expected);

        // when
        TeamPlayersResponse response = orchService.getTeamPlayers(teamId);

        // then
        assertThat(response).isSameAs(expected);

        verify(teamPlayerTxService).getTeamPlayers(teamId);
    }

    @Test
    @DisplayName("등록된 선수가 없는 팀은 빈 선수 목록을 반환한다")
    void getTeamPlayers_empty() {
        // given
        Long teamId = 1L;

        TeamPlayersResponse expected = TeamPlayersResponse.create(List.of());

        given(teamPlayerTxService.getTeamPlayers(teamId))
                .willReturn(expected);

        // when
        TeamPlayersResponse response = orchService.getTeamPlayers(teamId);

        // then
        assertThat(response).isSameAs(expected);
        assertThat(response.teamPlayers()).isEmpty();
        assertThat(response.teamPlayerCount()).isZero();

        verify(teamPlayerTxService).getTeamPlayers(teamId);
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(longs = {0L, -1L, -100L})
    @DisplayName("유효하지 않은 팀 ID를 전달하면 예외가 발생한다")
    void getTeamPlayers_invalidTeamId(Long teamId) {
        // when & then
        assertThatThrownBy(() -> orchService.getTeamPlayers(teamId))
                .isInstanceOf(InvalidTeamIdException.class);

        verifyNoInteractions(teamPlayerTxService);
    }

    @Test
    @DisplayName("존재하지 않는 팀을 조회하면 TxService의 예외를 그대로 전파한다")
    void getTeamPlayers_notFoundTeam() {
        // given
        Long teamId = 999L;

        NotFoundTeamException exception = new NotFoundTeamException();

        given(teamPlayerTxService.getTeamPlayers(teamId))
                .willThrow(exception);

        // when & then
        assertThatThrownBy(() -> orchService.getTeamPlayers(teamId))
                .isSameAs(exception);

        verify(teamPlayerTxService, times(1))
                .getTeamPlayers(teamId);
    }
}