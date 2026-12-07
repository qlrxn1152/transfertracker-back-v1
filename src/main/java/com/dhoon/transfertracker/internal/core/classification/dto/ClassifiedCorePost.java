package com.dhoon.transfertracker.internal.core.classification.dto;

import java.util.Set;

public record ClassifiedCorePost(
        Long postId,
        Set<Long> teamIds,
        Set<Long> playerIds
) {
}
