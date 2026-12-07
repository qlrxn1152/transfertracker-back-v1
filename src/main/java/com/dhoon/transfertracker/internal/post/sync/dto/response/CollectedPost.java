package com.dhoon.transfertracker.internal.post.sync.dto.response;

import com.dhoon.transfertracker.external.x.dto.response.XPostsResponse;
import com.dhoon.transfertracker.internal.post.domain.PostJournalist;

import java.time.Instant;

public record CollectedPost(
        PostJournalist journalist,
        String externalPostId,
        String content,
        Instant externalPostCreatedAt
) {

    public static CollectedPost create(XPostsResponse.Post post, PostJournalist journalist) {
        return new CollectedPost(
                journalist,
                post.id(),
                post.text(),
                Instant.parse(post.createdAt())
        );
    }
}
