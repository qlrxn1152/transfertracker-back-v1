package com.dhoon.transfertracker.internal.post.query.dto.response;

import org.springframework.data.domain.Slice;

import java.util.List;

public record PostSliceResponse(
        List<PostResponse> corePosts,
        boolean hasNext,
        boolean hasPrevious
) {

    public static PostSliceResponse create(Slice<PostResponse> slice) {
        return new PostSliceResponse(slice.getContent(), slice.hasNext(), slice.hasPrevious());
    }
}
