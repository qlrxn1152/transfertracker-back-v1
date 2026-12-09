package com.dhoon.transfertracker.internal.team.query.dto.response;

import com.dhoon.transfertracker.internal.team.domain.LeagueCode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Slice;
import org.springframework.data.domain.SliceImpl;

import java.util.List;

import static org.assertj.core.api.Assertions.*;

class TeamListResponseTest {

    @Test
    @DisplayName("Slice에 포함된 팀 목록을 응답 DTO로 변환한다.")
    void of() {
        // given
        TeamItemResponse arsenal = new TeamItemResponse(
                1L,
                "아스널",
                "https://media.api-sports.io/football/teams/42.png",
                LeagueCode.EPL
        );

        TeamItemResponse chelsea = new TeamItemResponse(
                2L,
                "첼시",
                "https://media.api-sports.io/football/teams/49.png",
                LeagueCode.EPL
        );

        Slice<TeamItemResponse> slice = new SliceImpl<>(
                List.of(arsenal, chelsea),
                PageRequest.of(0, 20),
                false
        );

        // when
        TeamListResponse response = TeamListResponse.of(slice);

        // then
        assertThat(response.teams())
                .containsExactly(arsenal, chelsea);

        assertThat(response.hasNext()).isFalse();
        assertThat(response.hasPrevious()).isFalse();
    }

    @ParameterizedTest
    @CsvSource({
            "0, true, false",
            "1, true, true",
            "2, false, true",
            "0, false, false"
    })
    @DisplayName("Slice의 페이지네이션 정보를 응답 DTO에 유지한다.")
    void of_pagination(
            int page,
            boolean hasNext,
            boolean hasPrevious
    ) {
        // given
        TeamItemResponse team = new TeamItemResponse(
                1L,
                "아스널",
                "https://media.api-sports.io/football/teams/42.png",
                LeagueCode.EPL
        );

        Slice<TeamItemResponse> slice = new SliceImpl<>(
                List.of(team),
                PageRequest.of(page, 20),
                hasNext
        );

        // when
        TeamListResponse response = TeamListResponse.of(slice);

        // then
        assertThat(response.teams()).containsExactly(team);
        assertThat(response.hasNext()).isEqualTo(hasNext);
        assertThat(response.hasPrevious()).isEqualTo(hasPrevious);
    }

    @Test
    @DisplayName("검색 결과가 없으면 빈 팀 목록을 반환한다.")
    void of_emptySlice() {
        // given
        Slice<TeamItemResponse> slice = new SliceImpl<>(
                List.of(),
                PageRequest.of(0, 20),
                false
        );

        // when
        TeamListResponse response = TeamListResponse.of(slice);

        // then
        assertThat(response.teams()).isEmpty();
        assertThat(response.hasNext()).isFalse();
        assertThat(response.hasPrevious()).isFalse();
    }
}