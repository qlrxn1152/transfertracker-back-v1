package com.dhoon.transfertracker.external.x.dto.response;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.time.Instant;
import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
public record XPostsResponse(
        List<Post> data,
        Meta meta,
        List<ApiError> errors
) {

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Post(
            String id,
            String text,

            @JsonProperty("created_at")
            String createdAt
    ) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Meta(
            @JsonProperty("result_count")
            Integer resultCount,

            @JsonProperty("newest_id")
            String newestId,

            @JsonProperty("oldest_id")
            String oldestId,

            @JsonProperty("next_token")
            String nextToken,

            @JsonProperty("previous_token")
            String previousToken
    ) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record ApiError(
            String title,
            String detail,
            String type
    ) {
    }
}