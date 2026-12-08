package com.dhoon.transfertracker.internal.post.query.dto.response;

import com.dhoon.transfertracker.internal.post.domain.Post;
import com.dhoon.transfertracker.internal.post.domain.PostTeam;

import java.time.Instant;

public record PostTeamDetailResponse(
        Long postId,
        String content,
        Instant postCreatedAt
) {

    public static PostTeamDetailResponse of(PostTeam postTeam) {
        Post post = postTeam.getPost();

        return new PostTeamDetailResponse(
                post.getId(),
                post.getContent(),
                post.getContentCreatedAt()
        );
    }


}
