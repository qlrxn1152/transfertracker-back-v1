package com.dhoon.transfertracker.internal.player.sync.service.impl;

import com.dhoon.transfertracker.internal.player.domain.Player;
import com.dhoon.transfertracker.internal.player.repository.PlayerRepository;
import com.dhoon.transfertracker.internal.player.sync.dto.PlayerSyncData;
import com.dhoon.transfertracker.internal.player.sync.dto.record.PlayerSaveResponse;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.InOrder;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.dao.DataIntegrityViolationException;

import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.BDDMockito.*;

@ExtendWith(MockitoExtension.class)
class PlayerSyncTxServiceTest {

    @Mock
    private PlayerRepository playerRepository;

    @InjectMocks
    private PlayerSyncTxService txService;


    @Test
    @DisplayName("동일한 API ID의 선수가 존재하면 기존 선수 정보를 반환한다")
    void syncPlayer_existingPlayer() {

        // given
        Long playerApiId = 1485L;

        PlayerSyncData syncData = new PlayerSyncData(
                playerApiId,
                "Bruno Fernandes"
        );

        Player existingPlayer = createPlayer(
                1L,
                playerApiId,
                "Bruno Fernandes"
        );

        given(playerRepository.findByApiFootballId(playerApiId))
                .willReturn(Optional.of(existingPlayer));

        // when
        PlayerSaveResponse response = txService.syncPlayer(syncData);

        // then
        assertThat(response.playerId()).isEqualTo(1L);
        assertThat(response.playerApiId()).isEqualTo(playerApiId);
        assertThat(response.playerName()).isEqualTo("Bruno Fernandes");

        verify(playerRepository).findByApiFootballId(playerApiId);
        verify(playerRepository, never()).save(any(Player.class));

        verifyNoMoreInteractions(playerRepository);
    }


    @Test
    @DisplayName("기존 선수와 외부 API의 이름이 달라도 기존 선수 정보를 유지한다")
    void syncPlayer_preserveExistingPlayer() {

        // given
        Long playerApiId = 1485L;

        PlayerSyncData syncData = new PlayerSyncData(
                playerApiId,
                "Bruno Miguel Fernandes"
        );

        Player existingPlayer = createPlayer(
                1L,
                playerApiId,
                "Bruno Fernandes"
        );

        given(playerRepository.findByApiFootballId(playerApiId))
                .willReturn(Optional.of(existingPlayer));

        // when
        PlayerSaveResponse response = txService.syncPlayer(syncData);

        // then
        assertThat(response.playerId()).isEqualTo(1L);
        assertThat(response.playerApiId()).isEqualTo(playerApiId);
        assertThat(response.playerName()).isEqualTo("Bruno Fernandes");

        verify(playerRepository).findByApiFootballId(playerApiId);
        verify(playerRepository, never()).save(any(Player.class));

        verifyNoMoreInteractions(playerRepository);
    }


    @Test
    @DisplayName("동일한 API ID의 선수가 존재하지 않으면 신규 선수를 저장한다")
    void syncPlayer_createNewPlayer() {

        // given
        Long playerApiId = 1485L;
        String playerName = "Bruno Fernandes";

        PlayerSyncData syncData = new PlayerSyncData(
                playerApiId,
                playerName
        );

        Player savedPlayer = createPlayer(
                1L,
                playerApiId,
                playerName
        );

        given(playerRepository.findByApiFootballId(playerApiId))
                .willReturn(Optional.empty());

        given(playerRepository.save(any(Player.class)))
                .willReturn(savedPlayer);

        // when
        PlayerSaveResponse response = txService.syncPlayer(syncData);

        // then
        assertThat(response.playerId()).isEqualTo(1L);
        assertThat(response.playerApiId()).isEqualTo(playerApiId);
        assertThat(response.playerName()).isEqualTo(playerName);

        ArgumentCaptor<Player> captor =
                ArgumentCaptor.forClass(Player.class);

        InOrder inOrder = inOrder(playerRepository);

        inOrder.verify(playerRepository)
                .findByApiFootballId(playerApiId);

        inOrder.verify(playerRepository)
                .save(captor.capture());

        Player capturedPlayer = captor.getValue();

        assertThat(capturedPlayer.getApiFootballId()).isEqualTo(playerApiId);
        assertThat(capturedPlayer.getPlayerName()).isEqualTo(playerName);

        verifyNoMoreInteractions(playerRepository);
    }


    @Test
    @DisplayName("기존 선수 조회 중 예외가 발생하면 신규 선수를 저장하지 않는다")
    void syncPlayer_findFailure() {

        // given
        Long playerApiId = 1485L;

        PlayerSyncData syncData = new PlayerSyncData(
                playerApiId,
                "Bruno Fernandes"
        );

        DataAccessResourceFailureException exception = new DataAccessResourceFailureException("선수 조회 실패");

        given(playerRepository.findByApiFootballId(playerApiId))
                .willThrow(exception);

        // when & then
        assertThatThrownBy(() -> txService.syncPlayer(syncData))
                .isSameAs(exception);

        verify(playerRepository).findByApiFootballId(playerApiId);
        verify(playerRepository, never()).save(any(Player.class));

        verifyNoMoreInteractions(playerRepository);
    }


    @Test
    @DisplayName("신규 선수 저장 중 예외가 발생하면 그대로 전파한다")
    void syncPlayer_saveFailure() {

        // given
        Long playerApiId = 1485L;

        PlayerSyncData syncData = new PlayerSyncData(
                playerApiId,
                "Bruno Fernandes"
        );

        DataIntegrityViolationException exception = new DataIntegrityViolationException("선수 저장 실패");

        given(playerRepository.findByApiFootballId(playerApiId))
                .willReturn(Optional.empty());

        given(playerRepository.save(any(Player.class)))
                .willThrow(exception);

        // when & then
        assertThatThrownBy(() -> txService.syncPlayer(syncData))
                .isSameAs(exception);

        InOrder inOrder = inOrder(playerRepository);

        inOrder.verify(playerRepository).findByApiFootballId(playerApiId);
        inOrder.verify(playerRepository).save(any(Player.class));

        verifyNoMoreInteractions(playerRepository);
    }


    private Player createPlayer(
            Long playerId,
            Long playerApiId,
            String playerName
    ) {

        Player player = mock(Player.class);

        given(player.getId()).willReturn(playerId);
        given(player.getApiFootballId()).willReturn(playerApiId);
        given(player.getDisplayName()).willReturn(playerName);

        return player;
    }
}