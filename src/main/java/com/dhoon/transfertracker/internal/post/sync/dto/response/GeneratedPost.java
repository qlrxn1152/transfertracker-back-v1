package com.dhoon.transfertracker.internal.post.sync.dto.response;

import com.dhoon.transfertracker.external.openai.dto.response.PostGenerationResponse;
import com.dhoon.transfertracker.internal.post.domain.PostJournalist;

import java.time.Instant;

public record GeneratedPost(
        PostJournalist journalist,
        String externalPostId,
        String content,
        Instant externalPostCreatedAt,
        boolean transferRelated
) {

    public static GeneratedPost create(
            CollectedPost collectedPost,
            PostGenerationResponse.Post generatedPost
    ) {
        return new GeneratedPost(
                collectedPost.journalist(),
                collectedPost.externalPostId(),
                generatedPost.generationContent(),
                collectedPost.externalPostCreatedAt(),
                generatedPost.transferRelated()
        );
    }
}