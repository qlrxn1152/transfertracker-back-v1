package com.dhoon.transfertracker.internal.player.sync.service.impl;

import com.dhoon.transfertracker.internal.player.domain.Player;
import com.dhoon.transfertracker.internal.player.repository.PlayerRepository;
import com.dhoon.transfertracker.internal.sync.player.dto.PlayerSyncData;
import com.dhoon.transfertracker.internal.sync.player.dto.record.PlayerSaveResponse;
import com.dhoon.transfertracker.internal.sync.player.service.impl.PlayerSyncTxService;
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
    @DisplayName("동일한 API ID의 선수가 존재하면 기존 선수 정보를 반환하고 별칭을 등록한다")
    void syncPlayer_existingPlayer() {

        // given
        Long playerApiId = 1485L;

        PlayerSyncData syncData = new PlayerSyncData(
                playerApiId,
                "Bruno Fernandes",
                "Bruno Miguel Fernandes"
        );

        Player existingPlayer = createPlayer(
                1L,
                playerApiId,
                "Bruno Fernandes",
                "브루노 페르난데스"
        );

        given(playerRepository.findByApiFootballId(playerApiId))
                .willReturn(Optional.of(existingPlayer));

        // when
        PlayerSaveResponse response =
                txService.syncPlayer(syncData);

        // then
        assertThat(response.playerId()).isEqualTo(1L);
        assertThat(response.playerApiId()).isEqualTo(playerApiId);
        assertThat(response.playerName())
                .isEqualTo("브루노 페르난데스");

        InOrder inOrder = inOrder(playerRepository);

        inOrder.verify(playerRepository)
                .findByApiFootballId(playerApiId);

        inOrder.verify(playerRepository)
                .registerAliases(
                        existingPlayer,
                        "Bruno Fernandes",
                        "브루노 페르난데스",
                        "Bruno Fernandes",
                        "Bruno Miguel Fernandes",
                        null
                );

        verify(playerRepository, never())
                .save(any(Player.class));

        verifyNoMoreInteractions(playerRepository);
    }


    @Test
    @DisplayName("외부 API의 이름이 달라도 기존 선수 정보를 유지하고 별칭을 등록한다")
    void syncPlayer_preserveExistingPlayer() {

        // given
        Long playerApiId = 1485L;

        PlayerSyncData syncData = new PlayerSyncData(
                playerApiId,
                "Bruno Miguel Fernandes",
                "Bruno Miguel Fernandes"
        );

        Player existingPlayer = createPlayer(
                1L,
                playerApiId,
                "Bruno Fernandes",
                null
        );

        given(playerRepository.findByApiFootballId(playerApiId))
                .willReturn(Optional.of(existingPlayer));

        // when
        PlayerSaveResponse response =
                txService.syncPlayer(syncData);

        // then
        assertThat(response.playerId()).isEqualTo(1L);
        assertThat(response.playerApiId()).isEqualTo(playerApiId);
        assertThat(response.playerName())
                .isEqualTo("Bruno Fernandes");

        verify(playerRepository)
                .findByApiFootballId(playerApiId);

        verify(playerRepository)
                .registerAliases(
                        existingPlayer,
                        "Bruno Fernandes",
                        null,
                        "Bruno Miguel Fernandes",
                        "Bruno Miguel Fernandes",
                        null
                );

        verify(playerRepository, never())
                .save(any(Player.class));

        verifyNoMoreInteractions(playerRepository);
    }


    @Test
    @DisplayName("동일한 API ID의 선수가 존재하지 않으면 신규 선수를 저장하고 별칭을 등록한다")
    void syncPlayer_createNewPlayer() {

        // given
        Long playerApiId = 1485L;
        String playerName = "Bruno Fernandes";

        PlayerSyncData syncData = new PlayerSyncData(
                playerApiId,
                playerName,
                "Bruno Miguel Fernandes"
        );

        Player savedPlayer = createPlayer(
                1L,
                playerApiId,
                playerName,
                null
        );

        given(playerRepository.findByApiFootballId(playerApiId))
                .willReturn(Optional.empty());

        given(playerRepository.save(any(Player.class)))
                .willReturn(savedPlayer);

        // when
        PlayerSaveResponse response =
                txService.syncPlayer(syncData);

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

        inOrder.verify(playerRepository)
                .registerAliases(
                        savedPlayer,
                        playerName,
                        null,
                        playerName,
                        "Bruno Miguel Fernandes",
                        null
                );

        Player capturedPlayer = captor.getValue();

        assertThat(capturedPlayer.getApiFootballId())
                .isEqualTo(playerApiId);

        assertThat(capturedPlayer.getPlayerName())
                .isEqualTo(playerName);

        verifyNoMoreInteractions(playerRepository);
    }


    @Test
    @DisplayName("축약된 선수 이름과 전체 이름이 일치하면 짧은 표시 이름도 별칭으로 등록한다")
    void syncPlayer_registerShortDisplayName() {

        // given
        Long playerApiId = 1485L;

        PlayerSyncData syncData = new PlayerSyncData(
                playerApiId,
                "B. Fernandes",
                "Bruno Miguel Fernandes"
        );

        Player existingPlayer = createPlayer(
                1L,
                playerApiId,
                "B. Fernandes",
                null
        );

        given(playerRepository.findByApiFootballId(playerApiId))
                .willReturn(Optional.of(existingPlayer));

        // when
        PlayerSaveResponse response =
                txService.syncPlayer(syncData);

        // then
        assertThat(response.playerId()).isEqualTo(1L);
        assertThat(response.playerApiId()).isEqualTo(playerApiId);
        assertThat(response.playerName()).isEqualTo("B. Fernandes");

        verify(playerRepository)
                .findByApiFootballId(playerApiId);

        verify(playerRepository)
                .registerAliases(
                        existingPlayer,
                        "B. Fernandes",
                        null,
                        "B. Fernandes",
                        "Bruno Miguel Fernandes",
                        "Bruno Fernandes"
                );

        verify(playerRepository, never())
                .save(any(Player.class));

        verifyNoMoreInteractions(playerRepository);
    }


    @Test
    @DisplayName("외부 API의 전체 이름이 없어도 선수 동기화와 별칭 등록을 수행한다")
    void syncPlayer_withoutFullName() {

        // given
        Long playerApiId = 1485L;

        PlayerSyncData syncData = new PlayerSyncData(
                playerApiId,
                "Bruno Fernandes"
        );

        Player existingPlayer = createPlayer(
                1L,
                playerApiId,
                "Bruno Fernandes",
                null
        );

        given(playerRepository.findByApiFootballId(playerApiId))
                .willReturn(Optional.of(existingPlayer));

        // when
        PlayerSaveResponse response =
                txService.syncPlayer(syncData);

        // then
        assertThat(response.playerId()).isEqualTo(1L);
        assertThat(response.playerApiId()).isEqualTo(playerApiId);
        assertThat(response.playerName())
                .isEqualTo("Bruno Fernandes");

        verify(playerRepository)
                .findByApiFootballId(playerApiId);

        verify(playerRepository)
                .registerAliases(
                        existingPlayer,
                        "Bruno Fernandes",
                        null,
                        "Bruno Fernandes",
                        null,
                        null
                );

        verifyNoMoreInteractions(playerRepository);
    }


    @Test
    @DisplayName("기존 선수 조회 중 예외가 발생하면 신규 저장과 별칭 등록을 수행하지 않는다")
    void syncPlayer_findFailure() {

        // given
        Long playerApiId = 1485L;

        PlayerSyncData syncData = new PlayerSyncData(
                playerApiId,
                "Bruno Fernandes"
        );

        DataAccessResourceFailureException exception =
                new DataAccessResourceFailureException(
                        "선수 조회 실패"
                );

        given(playerRepository.findByApiFootballId(playerApiId))
                .willThrow(exception);

        // when & then
        assertThatThrownBy(() ->
                txService.syncPlayer(syncData))
                .isSameAs(exception);

        verify(playerRepository)
                .findByApiFootballId(playerApiId);

        verify(playerRepository, never())
                .save(any(Player.class));

        verifyNoMoreInteractions(playerRepository);
    }


    @Test
    @DisplayName("신규 선수 저장 중 예외가 발생하면 별칭을 등록하지 않고 예외를 전파한다")
    void syncPlayer_saveFailure() {

        // given
        Long playerApiId = 1485L;

        PlayerSyncData syncData = new PlayerSyncData(
                playerApiId,
                "Bruno Fernandes"
        );

        DataIntegrityViolationException exception =
                new DataIntegrityViolationException(
                        "선수 저장 실패"
                );

        given(playerRepository.findByApiFootballId(playerApiId))
                .willReturn(Optional.empty());

        given(playerRepository.save(any(Player.class)))
                .willThrow(exception);

        // when & then
        assertThatThrownBy(() ->
                txService.syncPlayer(syncData))
                .isSameAs(exception);

        InOrder inOrder = inOrder(playerRepository);

        inOrder.verify(playerRepository)
                .findByApiFootballId(playerApiId);

        inOrder.verify(playerRepository)
                .save(any(Player.class));

        verifyNoMoreInteractions(playerRepository);
    }


    @Test
    @DisplayName("선수 별칭 등록 중 예외가 발생하면 그대로 전파한다")
    void syncPlayer_aliasRegistrationFailure() {

        // given
        Long playerApiId = 1485L;

        PlayerSyncData syncData = new PlayerSyncData(
                playerApiId,
                "Bruno Fernandes",
                "Bruno Miguel Fernandes"
        );

        Player existingPlayer = mock(Player.class);

        given(existingPlayer.getPlayerName())
                .willReturn("Bruno Fernandes");

        given(playerRepository.findByApiFootballId(playerApiId))
                .willReturn(Optional.of(existingPlayer));

        DataIntegrityViolationException exception =
                new DataIntegrityViolationException(
                        "선수 별칭 등록 실패"
                );

        willThrow(exception)
                .given(playerRepository)
                .registerAliases(
                        existingPlayer,
                        "Bruno Fernandes",
                        null,
                        "Bruno Fernandes",
                        "Bruno Miguel Fernandes",
                        null
                );

        // when & then
        assertThatThrownBy(() ->
                txService.syncPlayer(syncData))
                .isSameAs(exception);

        InOrder inOrder = inOrder(playerRepository);

        inOrder.verify(playerRepository)
                .findByApiFootballId(playerApiId);

        inOrder.verify(playerRepository)
                .registerAliases(
                        existingPlayer,
                        "Bruno Fernandes",
                        null,
                        "Bruno Fernandes",
                        "Bruno Miguel Fernandes",
                        null
                );

        verify(playerRepository, never())
                .save(any(Player.class));

        verifyNoMoreInteractions(playerRepository);
    }


    private Player createPlayer(
            Long playerId,
            Long playerApiId,
            String playerName,
            String playerNameKo
    ) {

        Player player = mock(Player.class);

        given(player.getId()).willReturn(playerId);
        given(player.getApiFootballId()).willReturn(playerApiId);
        given(player.getPlayerName()).willReturn(playerName);
        given(player.getPlayerNameKo()).willReturn(playerNameKo);

        given(player.getDisplayName()).willReturn(
                playerNameKo != null ? playerNameKo : playerName
        );

        return player;
    }
}