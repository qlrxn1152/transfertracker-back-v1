package com.dhoon.transfertracker.external.openai.dto.response;


import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
public record CorePostGenerationResponse(
        List<Post> posts
) {

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Post(
            String externalPostId,
            Boolean newsworthy,
            Boolean transferRelated,
            String generationContent
    ) {
    }
}