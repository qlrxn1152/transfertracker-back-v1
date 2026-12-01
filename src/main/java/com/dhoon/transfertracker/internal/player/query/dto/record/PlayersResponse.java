package com.dhoon.transfertracker.internal.player.query.dto.record;

import com.dhoon.transfertracker.internal.player.domain.Player;
import org.springframework.data.domain.Slice;

import java.util.List;

public record PlayersResponse(
        List<PlayerItemResponse> players,
        boolean hasNext,
        boolean hasPrevious
) {

    public static PlayersResponse create(Slice<PlayerItemResponse> slice) {
        return new PlayersResponse(
                slice.getContent(),
                slice.hasNext(),
                slice.hasPrevious()
        );
    }
}
