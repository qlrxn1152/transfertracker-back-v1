package com.dhoon.transfertracker.internal.team.query.dto.response;

import com.dhoon.transfertracker.internal.post.query.dto.response.PostsResponseDto;
import com.dhoon.transfertracker.internal.teamplayer.query.dto.response.TeamPlayersResponse;

public record TeamDetailResponse(
        TeamItemResponse teamDetail,
        TeamPlayersResponse teamPlayers,
        PostsResponseDto teamPosts
) {
}
