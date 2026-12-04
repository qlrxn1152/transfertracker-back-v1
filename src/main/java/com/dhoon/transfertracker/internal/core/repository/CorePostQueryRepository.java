package com.dhoon.transfertracker.internal.core.repository;

import com.dhoon.transfertracker.internal.core.domain.CorePost;
import com.dhoon.transfertracker.internal.core.query.dto.request.CorePostSearchCondition;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;

public interface CorePostQueryRepository {

    Slice<CorePost> search(CorePostSearchCondition condition, Pageable pageable);
}
