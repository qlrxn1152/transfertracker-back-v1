package com.dhoon.transfertracker.external.openai.dto.request;

import com.dhoon.transfertracker.internal.post.domain.Post;

import java.util.List;

public record CorePostGenerationRequest(
        List<Post> posts
) {

    public record Post(
            String externalPostId,
            String journalistName,
            String content
    ){}
}
