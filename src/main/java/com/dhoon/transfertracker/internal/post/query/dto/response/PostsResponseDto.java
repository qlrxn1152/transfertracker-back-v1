package com.dhoon.transfertracker.internal.post.query.dto.response;

import org.springframework.data.domain.Slice;

import java.util.List;

public record PostsResponseDto(
        List<PostTeamDetailResponse> posts,
        boolean hasNext,
        boolean hasPrevious
) {

    public static PostsResponseDto of(Slice<PostTeamDetailResponse> slice) {
        return new PostsResponseDto(slice.getContent(), slice.hasNext(), slice.hasPrevious());
    }
}
