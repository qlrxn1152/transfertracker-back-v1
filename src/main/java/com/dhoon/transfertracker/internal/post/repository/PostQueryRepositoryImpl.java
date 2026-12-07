package com.dhoon.transfertracker.internal.post.repository;

import com.dhoon.transfertracker.internal.post.domain.Post;
import com.dhoon.transfertracker.internal.post.domain.PostJournalist;
import com.dhoon.transfertracker.internal.post.query.dto.request.PostSearchCondition;
import com.querydsl.core.types.dsl.BooleanExpression;
import com.querydsl.jpa.impl.JPAQueryFactory;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
import org.springframework.data.domain.SliceImpl;

import java.util.List;

import static com.dhoon.transfertracker.internal.post.domain.QPost.post;

@RequiredArgsConstructor
public class PostQueryRepositoryImpl implements PostQueryRepository {

    private final JPAQueryFactory qf;

    @Override
    public Slice<Post> search(PostSearchCondition condition, Pageable pageable) {
        PostJournalist journalist = condition.journalist();
        Boolean transferRelated = condition.transferRelated();
        String keyword = condition.keyword();

        BooleanExpression[] conditions = {
                transferRelatedEq(transferRelated),
                journalistEq(journalist),
                keywordContains(keyword)
        };

        int pageSize = pageable.getPageSize();

        List<Post> content = qf.selectFrom(post)
                .where(conditions)
                .orderBy(post.contentCreatedAt.desc(), post.id.desc())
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
        return journalist == null ? null : post.journalist.eq(journalist);
    }

    private BooleanExpression transferRelatedEq(Boolean transferRelated) {
        return transferRelated == null ? null : post.transferRelated.eq(transferRelated);
    }

    private BooleanExpression keywordContains(String keyword) {
        return keyword == null || keyword.isBlank() ? null : post.content.containsIgnoreCase(keyword.strip());
    }



}
