package com.dhoon.transfertracker.internal.core.query.dto.request;

import com.dhoon.transfertracker.internal.post.domain.PostJournalist;

public record CorePostSearchCondition(
        PostJournalist journalist,
        Boolean transferRelated,
        String keyword
) {
}
