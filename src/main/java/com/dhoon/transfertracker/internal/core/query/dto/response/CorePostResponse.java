package com.dhoon.transfertracker.internal.core.query.dto.response;

import com.dhoon.transfertracker.internal.core.domain.CorePost;
import com.dhoon.transfertracker.internal.post.domain.PostJournalist;

import java.time.Instant;

public record CorePostResponse(
        Long postId,
        PostJournalist journalist,
        String content,
        String externalPostId,
        Instant externalPostCreatedAt,
        Instant contentCreatedAt,
        boolean transferRelated
) {

    public static CorePostResponse create(CorePost corePost) {
        return new CorePostResponse(
                corePost.getId(),
                corePost.getJournalist(),
                corePost.getContent(),
                corePost.getExternalPostId(),
                corePost.getExternalPostCreatedAt(),
                corePost.getContentCreatedAt(),
                corePost.isTransferRelated()
        );
    }
}
