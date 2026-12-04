package com.dhoon.transfertracker.internal.core.repository;

import com.dhoon.transfertracker.internal.core.domain.CorePost;
import com.dhoon.transfertracker.internal.core.domain.QCorePost;
import com.dhoon.transfertracker.internal.core.query.dto.request.CorePostSearchCondition;
import com.dhoon.transfertracker.internal.post.domain.PostJournalist;
import com.querydsl.core.types.Predicate;
import com.querydsl.core.types.dsl.BooleanExpression;
import com.querydsl.jpa.impl.JPAQuery;
import com.querydsl.jpa.impl.JPAQueryFactory;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.*;
import org.springframework.data.support.PageableExecutionUtils;

import java.util.List;

import static com.dhoon.transfertracker.internal.core.domain.QCorePost.*;

@RequiredArgsConstructor
public class CorePostQueryRepositoryImpl implements CorePostQueryRepository{

    private final JPAQueryFactory qf;

    @Override
    public Slice<CorePost> search(CorePostSearchCondition condition, Pageable pageable) {
        PostJournalist journalist = condition.journalist();
        Boolean transferRelated = condition.transferRelated();
        String keyword = condition.keyword();

        BooleanExpression[] conditions = {
                transferRelatedEq(transferRelated),
                journalistEq(journalist),
                keywordContains(keyword)
        };

        int pageSize = pageable.getPageSize();

        List<CorePost> content = qf.selectFrom(corePost)
                .where(conditions)
                .orderBy(corePost.contentCreatedAt.desc(), corePost.id.desc())
                .offset(pageable.getOffset())
                .limit(pageSize + 1L)
                .fetch();

        boolean hasNext = content.size() > pageSize;

        if (hasNext) {
            content = content.subList(0, pageSize);
        }


        return new SliceImpl<>(content, pageable, hasNext);
    }

    private BooleanExpression journalistEq(PostJournalist journalist) {
        return journalist == null ? null : corePost.journalist.eq(journalist);
    }

    private BooleanExpression transferRelatedEq(Boolean transferRelated) {
        return transferRelated == null ? null : corePost.transferRelated.eq(transferRelated);
    }

    private BooleanExpression keywordContains(String keyword) {
        return keyword == null || keyword.isBlank() ? null : corePost.content.containsIgnoreCase(keyword.strip());
    }



}
