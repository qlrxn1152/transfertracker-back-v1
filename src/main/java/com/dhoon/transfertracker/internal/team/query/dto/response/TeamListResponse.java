package com.dhoon.transfertracker.internal.team.query.dto.response;

import com.dhoon.transfertracker.internal.team.query.dto.response.old.TeamItemResponseDto;
import org.springframework.data.domain.Slice;

import java.util.List;

public record TeamListResponse(
        List<TeamItemResponse> teams,
        boolean hasNext,
        boolean hasPrevious
) {

    public static TeamListResponse of(Slice<TeamItemResponse> slice) {
        return new TeamListResponse(slice.getContent(), slice.hasNext(), slice.hasPrevious());
    }
}
