package com.dhoon.transfertracker.internal.player.domain;

import com.dhoon.transfertracker.internal.player.exception.InvalidPlayerApiIdException;
import com.dhoon.transfertracker.internal.player.exception.InvalidPlayerNameException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.*;

class PlayerTest {

    // =============================================
    // Player 생성
    // =============================================

    @Test
    @DisplayName("정상적인 선수 정보로 Player를 생성한다")
    void createPlayer() {

        // given
        String playerName = "Bruno Fernandes";
        Long apiFootballId = 111L;

        // when
        Player player = Player.createPlayer(
                playerName,
                apiFootballId
        );

        // then
        assertThat(player.getId()).isNull();
        assertThat(player.getPlayerName()).isEqualTo(playerName);
        assertThat(player.getApiFootballId()).isEqualTo(apiFootballId);
        assertThat(player.getPlayerNameKo()).isNull();
        assertThat(player.getDisplayName()).isEqualTo(playerName);
    }

    @Test
    @DisplayName("선수 이름의 앞뒤 공백을 제거한 후 Player를 생성한다")
    void createPlayerWithNormalizedName() {

        // given
        String playerName = "   Bruno Fernandes   ";
        Long apiFootballId = 111L;

        // when
        Player player = Player.createPlayer(
                playerName,
                apiFootballId
        );

        // then
        assertThat(player.getPlayerName())
                .isEqualTo("Bruno Fernandes");

        assertThat(player.getDisplayName())
                .isEqualTo("Bruno Fernandes");
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {
            " ",
            "   ",
            "\t",
            "\n",
            "null",
            "NULL",
            "Null",
            " null "
    })
    @DisplayName("유효하지 않은 선수 이름으로 생성하면 예외가 발생한다")
    void createPlayerFailInvalidName(String playerName) {

        // given
        Long apiFootballId = 111L;

        // when & then
        assertThatThrownBy(() -> Player.createPlayer(playerName, apiFootballId))
                .isExactlyInstanceOf(InvalidPlayerNameException.class);
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(longs = {0L, -1L, -100L})
    @DisplayName("유효하지 않은 API Football ID로 생성하면 예외가 발생한다")
    void createPlayerFailInvalidApiFootballId(
            Long apiFootballId
    ) {

        // given
        String playerName = "Bruno Fernandes";

        // when & then
        assertThatThrownBy(() -> Player.createPlayer(playerName, apiFootballId))
                .isExactlyInstanceOf(InvalidPlayerApiIdException.class);
    }

    @Test
    @DisplayName("API Football ID의 최솟값인 1로 Player를 생성할 수 있다")
    void createPlayerWithMinimumApiFootballId() {

        // given
        Long apiFootballId = 1L;

        // when
        Player player = Player.createPlayer(
                "Bruno Fernandes",
                apiFootballId
        );

        // then
        assertThat(player.getApiFootballId()).isEqualTo(1L);
    }


    // =============================================
    // 한국어 이름 등록 및 변경
    // =============================================

    @Test
    @DisplayName("선수에게 정상적인 한국어 이름을 등록한다")
    void assignKoPlayerName() {

        // given
        Player player = Player.createPlayer(
                "Bruno Fernandes",
                111L
        );

        String playerNameKo = "브루노 페르난데스";

        // when
        player.assignKoPlayerName(playerNameKo);

        // then
        assertThat(player.getPlayerNameKo())
                .isEqualTo(playerNameKo);

        assertThat(player.getPlayerName())
                .isEqualTo("Bruno Fernandes");

        assertThat(player.getApiFootballId())
                .isEqualTo(111L);

        assertThat(player.getDisplayName())
                .isEqualTo(playerNameKo);
    }

    @Test
    @DisplayName("한국어 이름의 앞뒤 공백을 제거한 후 등록한다")
    void assignNormalizedKoPlayerName() {

        // given
        Player player = Player.createPlayer(
                "Bruno Fernandes",
                111L
        );

        String playerNameKo = "   브루노 페르난데스   ";

        // when
        player.assignKoPlayerName(playerNameKo);

        // then
        assertThat(player.getPlayerNameKo())
                .isEqualTo("브루노 페르난데스");

        assertThat(player.getDisplayName())
                .isEqualTo("브루노 페르난데스");
    }

    @Test
    @DisplayName("이미 등록된 한국어 이름을 새로운 이름으로 변경한다")
    void updateKoPlayerName() {

        // given
        Player player = Player.createPlayer(
                "Bruno Fernandes",
                111L
        );

        player.assignKoPlayerName("브루노 페르난데즈");

        // when
        player.assignKoPlayerName("브루노");

        // then
        assertThat(player.getPlayerNameKo())
                .isEqualTo("브루노");

        assertThat(player.getDisplayName())
                .isEqualTo("브루노");

        assertThat(player.getPlayerName())
                .isEqualTo("Bruno Fernandes");

        assertThat(player.getApiFootballId())
                .isEqualTo(111L);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {
            " ",
            "   ",
            "\t",
            "\n",
            "null",
            "NULL",
            "Null",
            " null "
    })
    @DisplayName("유효하지 않은 한국어 이름을 등록하면 예외가 발생한다")
    void assignKoPlayerNameFailInvalidName(String playerNameKo) {

        // given
        Player player = Player.createPlayer(
                "Bruno Fernandes",
                111L
        );

        // when & then
        assertThatThrownBy(() -> player.assignKoPlayerName(playerNameKo))
                .isExactlyInstanceOf(InvalidPlayerNameException.class);

        assertThat(player.getPlayerNameKo()).isNull();
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {
            " ",
            "   ",
            "\t",
            "\n",
            "null",
            "NULL",
            "Null",
            " null "
    })
    @DisplayName("잘못된 한국어 이름으로 변경하면 기존 이름을 유지한다")
    void assignKoPlayerNameFailKeepsExistingName(String playerNameKo) {

        // given
        Player player = Player.createPlayer(
                "Bruno Fernandes",
                111L
        );

        player.assignKoPlayerName("브루노 페르난데스");

        // when & then
        assertThatThrownBy(() -> player.assignKoPlayerName(playerNameKo))
                .isExactlyInstanceOf(InvalidPlayerNameException.class);

        assertThat(player.getPlayerNameKo())
                .isEqualTo("브루노 페르난데스");

        assertThat(player.getDisplayName())
                .isEqualTo("브루노 페르난데스");

        assertThat(player.getPlayerName())
                .isEqualTo("Bruno Fernandes");

        assertThat(player.getApiFootballId())
                .isEqualTo(111L);
    }


    // =============================================
    // 표시 이름 조회
    // =============================================

    @Test
    @DisplayName("한국어 이름이 존재하지 않으면 영문 이름을 반환한다")
    void getDisplayNameWithoutKoName() {

        // given
        Player player = Player.createPlayer(
                "Bruno Fernandes",
                111L
        );

        // when
        String displayName = player.getDisplayName();

        // then
        assertThat(displayName).isEqualTo("Bruno Fernandes");
    }

    @Test
    @DisplayName("한국어 이름이 존재하면 한국어 이름을 우선 반환한다")
    void getDisplayNameWithKoName() {

        // given
        Player player = Player.createPlayer(
                "Bruno Fernandes",
                111L
        );

        player.assignKoPlayerName("브루노 페르난데스");

        // when
        String displayName = player.getDisplayName();

        // then
        assertThat(displayName).isEqualTo("브루노 페르난데스");
    }
}