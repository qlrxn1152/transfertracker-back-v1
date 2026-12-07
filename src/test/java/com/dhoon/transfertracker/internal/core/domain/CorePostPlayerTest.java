package com.dhoon.transfertracker.internal.core.domain;

import com.dhoon.transfertracker.internal.player.domain.Player;
import com.dhoon.transfertracker.internal.post.domain.PostJournalist;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

class CorePostPlayerTest {

    @Test
    @DisplayName("게시물과 선수를 정상적으로 연결한다")
    void createCorePostPlayer() {
        // given
        CorePost corePost = createPost();
        Player player = mock(Player.class);

        // when
        CorePostPlayer corePostPlayer =
                CorePostPlayer.create(corePost, player);

        // then
        assertThat(corePostPlayer.getCorePost()).isSameAs(corePost);
        assertThat(corePostPlayer.getPlayer()).isSameAs(player);
        assertThat(corePostPlayer.getId()).isNull();
    }

    @Test
    @DisplayName("게시물이 null이면 게시물과 선수를 연결할 수 없다")
    void createWithNullCorePost() {
        // given
        Player player = mock(Player.class);

        // when & then
        assertThatThrownBy(() -> CorePostPlayer.create(null, player))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("올바르지 않은 corePost 값입니다.");
    }

    @Test
    @DisplayName("선수가 null이면 게시물과 선수를 연결할 수 없다")
    void createWithNullPlayer() {
        // given
        CorePost corePost = createPost();

        // when & then
        assertThatThrownBy(() -> CorePostPlayer.create(corePost, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("올바르지 않은 player 값입니다.");
    }

    private CorePost createPost() {
        return CorePost.createPost(
                PostJournalist.FABRIZIO_ROMANO,
                "테스트 게시물",
                "100",
                Instant.parse("2025-01-01T10:00:00Z"),
                true
        );
    }
}