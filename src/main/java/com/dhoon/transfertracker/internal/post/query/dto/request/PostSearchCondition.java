package com.dhoon.transfertracker.internal.post.query.dto.request;

import com.dhoon.transfertracker.internal.post.domain.PostJournalist;

public record PostSearchCondition(
        PostJournalist journalist,
        Boolean transferRelated,
        String keyword
) {
}
