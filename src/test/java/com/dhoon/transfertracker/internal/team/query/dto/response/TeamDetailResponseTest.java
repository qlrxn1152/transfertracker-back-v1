package com.dhoon.transfertracker.internal.team.query.dto.response;

import com.dhoon.transfertracker.internal.post.query.dto.response.PostTeamDetailResponse;
import com.dhoon.transfertracker.internal.post.query.dto.response.PostsResponseDto;
import com.dhoon.transfertracker.internal.team.domain.LeagueCode;
import com.dhoon.transfertracker.internal.teamplayer.query.dto.response.TeamPlayerItemResponse;
import com.dhoon.transfertracker.internal.teamplayer.query.dto.response.TeamPlayersResponse;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.SliceImpl;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class TeamDetailResponseTest {

    @Test
    @DisplayName("팀 기본 정보, 소속 선수, 관련 게시물을 포함한 상세 응답을 생성한다.")
    void createTeamDetailResponse() {
        // given
        TeamItemResponse teamDetail = createTeamItemResponse();

        TeamPlayerItemResponse player1 = new TeamPlayerItemResponse(
                1L,
                "부카요 사카",
                "https://media.api-sports.io/football/players/1460.png"
        );

        TeamPlayerItemResponse player2 = new TeamPlayerItemResponse(
                2L,
                "마르틴 외데고르",
                "https://media.api-sports.io/football/players/1.png"
        );

        TeamPlayersResponse teamPlayers = TeamPlayersResponse.of(
                List.of(player1, player2)
        );

        PostTeamDetailResponse post1 = new PostTeamDetailResponse(
                1L,
                "아스널이 새로운 선수 영입을 추진하고 있다.",
                Instant.parse("2026-12-08T01:00:00Z")
        );

        PostTeamDetailResponse post2 = new PostTeamDetailResponse(
                2L,
                "아스널이 선수와 재계약 협상을 진행하고 있다.",
                Instant.parse("2026-12-07T01:00:00Z")
        );

        PostsResponseDto teamPosts = PostsResponseDto.of(
                new SliceImpl<>(
                        List.of(post1, post2),
                        PageRequest.of(0, 20),
                        true
                )
        );

        // when
        TeamDetailResponse response = new TeamDetailResponse(
                teamDetail,
                teamPlayers,
                teamPosts
        );

        // then
        assertThat(response.teamDetail()).isEqualTo(teamDetail);

        assertThat(response.teamPlayers().teamPlayers())
                .containsExactly(player1, player2);

        assertThat(response.teamPlayers().teamPlayerCount())
                .isEqualTo(2L);

        assertThat(response.teamPosts().posts())
                .containsExactly(post1, post2);

        assertThat(response.teamPosts().hasNext()).isTrue();
        assertThat(response.teamPosts().hasPrevious()).isFalse();
    }

    @Test
    @DisplayName("소속 선수가 없는 팀의 상세 응답을 생성할 수 있다.")
    void createTeamDetailResponse_withoutPlayers() {
        // given
        TeamItemResponse teamDetail = createTeamItemResponse();

        TeamPlayersResponse teamPlayers =
                TeamPlayersResponse.of(List.of());

        PostTeamDetailResponse post = new PostTeamDetailResponse(
                1L,
                "아스널 관련 소식",
                Instant.parse("2026-12-08T01:00:00Z")
        );

        PostsResponseDto teamPosts = PostsResponseDto.of(
                new SliceImpl<>(
                        List.of(post),
                        PageRequest.of(0, 20),
                        false
                )
        );

        // when
        TeamDetailResponse response = new TeamDetailResponse(
                teamDetail,
                teamPlayers,
                teamPosts
        );

        // then
        assertThat(response.teamDetail()).isEqualTo(teamDetail);

        assertThat(response.teamPlayers().teamPlayers()).isEmpty();
        assertThat(response.teamPlayers().teamPlayerCount())
                .isZero();

        assertThat(response.teamPosts().posts())
                .containsExactly(post);
    }

    @Test
    @DisplayName("관련 게시물이 없는 팀의 상세 응답을 생성할 수 있다.")
    void createTeamDetailResponse_withoutPosts() {
        // given
        TeamItemResponse teamDetail = createTeamItemResponse();

        TeamPlayerItemResponse player = new TeamPlayerItemResponse(
                1L,
                "부카요 사카",
                "https://media.api-sports.io/football/players/1460.png"
        );

        TeamPlayersResponse teamPlayers =
                TeamPlayersResponse.of(List.of(player));

        PostsResponseDto teamPosts = PostsResponseDto.of(
                new SliceImpl<>(
                        List.of(),
                        PageRequest.of(0, 20),
                        false
                )
        );

        // when
        TeamDetailResponse response = new TeamDetailResponse(
                teamDetail,
                teamPlayers,
                teamPosts
        );

        // then
        assertThat(response.teamDetail()).isEqualTo(teamDetail);

        assertThat(response.teamPlayers().teamPlayers())
                .containsExactly(player);

        assertThat(response.teamPlayers().teamPlayerCount())
                .isEqualTo(1L);

        assertThat(response.teamPosts().posts()).isEmpty();
        assertThat(response.teamPosts().hasNext()).isFalse();
        assertThat(response.teamPosts().hasPrevious()).isFalse();
    }

    @Test
    @DisplayName("소속 선수와 관련 게시물이 모두 없어도 상세 응답을 생성한다.")
    void createTeamDetailResponse_withoutPlayersAndPosts() {
        // given
        TeamItemResponse teamDetail = createTeamItemResponse();

        TeamPlayersResponse teamPlayers =
                TeamPlayersResponse.of(List.of());

        PostsResponseDto teamPosts = PostsResponseDto.of(
                new SliceImpl<>(
                        List.of(),
                        PageRequest.of(0, 20),
                        false
                )
        );

        // when
        TeamDetailResponse response = new TeamDetailResponse(
                teamDetail,
                teamPlayers,
                teamPosts
        );

        // then
        assertThat(response.teamDetail()).isEqualTo(teamDetail);

        assertThat(response.teamPlayers().teamPlayers()).isEmpty();
        assertThat(response.teamPlayers().teamPlayerCount())
                .isZero();

        assertThat(response.teamPosts().posts()).isEmpty();
        assertThat(response.teamPosts().hasNext()).isFalse();
        assertThat(response.teamPosts().hasPrevious()).isFalse();
    }

    // ========================================================

    private TeamItemResponse createTeamItemResponse() {
        return new TeamItemResponse(
                1L,
                "아스널",
                "https://media.api-sports.io/football/teams/42.png",
                LeagueCode.EPL
        );
    }
}