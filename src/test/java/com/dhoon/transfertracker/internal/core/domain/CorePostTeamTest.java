package com.dhoon.transfertracker.internal.core.domain;

import com.dhoon.transfertracker.internal.post.domain.PostJournalist;
import com.dhoon.transfertracker.internal.team.domain.Team;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

class CorePostTeamTest {

    @Test
    @DisplayName("게시물과 팀을 정상적으로 연결한다")
    void createCorePostTeam() {
        // given
        CorePost corePost = createPost();
        Team team = mock(Team.class);

        // when
        CorePostTeam corePostTeam =
                CorePostTeam.create(corePost, team);

        // then
        assertThat(corePostTeam.getCorePost()).isSameAs(corePost);
        assertThat(corePostTeam.getTeam()).isSameAs(team);
        assertThat(corePostTeam.getId()).isNull();
    }

    @Test
    @DisplayName("게시물이 null이면 게시물과 팀을 연결할 수 없다")
    void createWithNullCorePost() {
        // given
        Team team = mock(Team.class);

        // when & then
        assertThatThrownBy(() -> CorePostTeam.create(null, team))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("올바르지 않은 corePost 값입니다.");
    }

    @Test
    @DisplayName("팀이 null이면 게시물과 팀을 연결할 수 없다")
    void createWithNullTeam() {
        // given
        CorePost corePost = createPost();

        // when & then
        assertThatThrownBy(() -> CorePostTeam.create(corePost, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("올바르지 않은 team 값입니다.");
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