package com.dhoon.transfertracker.internal.post.query.dto.request;

import com.dhoon.transfertracker.internal.post.domain.PostJournalist;
import jakarta.validation.constraints.Positive;

public record PostSearchCondition(
        PostJournalist journalist,
        Boolean transferRelated,
        String keyword,
        @Positive Long teamId,
        @Positive Long playerId
) {
}
