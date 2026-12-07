package com.dhoon.transfertracker.internal.post.sync.dto.response;

import com.dhoon.transfertracker.external.openai.dto.response.CorePostGenerationResponse;
import com.dhoon.transfertracker.internal.post.domain.PostJournalist;

import java.time.Instant;

public record GeneratedCorePost(
        PostJournalist journalist,
        String externalPostId,
        String content,
        Instant externalPostCreatedAt,
        boolean transferRelated
) {

    public static GeneratedCorePost create(
            CollectedPost collectedPost,
            CorePostGenerationResponse.Post generatedPost
    ) {
        return new GeneratedCorePost(
                collectedPost.journalist(),
                collectedPost.externalPostId(),
                generatedPost.generationContent(),
                collectedPost.externalPostCreatedAt(),
                generatedPost.transferRelated()
        );
    }
}