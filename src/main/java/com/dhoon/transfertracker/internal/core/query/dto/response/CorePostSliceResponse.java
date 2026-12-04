package com.dhoon.transfertracker.internal.core.query.dto.response;

import org.springframework.data.domain.Slice;

import java.util.List;

public record CorePostSliceResponse(
        List<CorePostResponse> corePosts,
        boolean hasNext,
        boolean hasPrevious
) {

    public static CorePostSliceResponse create(Slice<CorePostResponse> slice) {
        return new CorePostSliceResponse(slice.getContent(), slice.hasNext(), slice.hasPrevious());
    }
}
