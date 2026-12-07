package com.dhoon.transfertracker.internal.post.query.dto.response;

import com.dhoon.transfertracker.internal.post.domain.Post;
import com.dhoon.transfertracker.internal.post.domain.PostJournalist;

import java.time.Instant;
import java.util.List;

public record PostResponse(
        Long postId,
        PostJournalist journalist,
        String content,
        String externalPostId,
        Instant externalPostCreatedAt,
        Instant contentCreatedAt,
        boolean transferRelated,
        List<PostTeamResponse> teams,
        List<PostPlayerResponse> players
) {

    public static PostResponse create(
            Post post,
            List<PostTeamResponse> teams,
            List<PostPlayerResponse> players
    ) {
        return new PostResponse(
                post.getId(),
                post.getJournalist(),
                post.getContent(),
                post.getExternalPostId(),
                post.getExternalPostCreatedAt(),
                post.getContentCreatedAt(),
                post.isTransferRelated(),
                teams,
                players
        );
    }
}