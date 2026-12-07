package com.dhoon.transfertracker.internal.post.classification.dto;

import java.util.Set;

public record ClassifiedPost(
        Long postId,
        Set<Long> teamIds,
        Set<Long> playerIds
) {
}
