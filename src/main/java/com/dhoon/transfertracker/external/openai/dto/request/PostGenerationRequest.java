package com.dhoon.transfertracker.external.openai.dto.request;

import java.util.List;

public record PostGenerationRequest(
        List<Post> posts
) {

    public record Post(
            String externalPostId,
            String journalistName,
            String content
    ){}
}
