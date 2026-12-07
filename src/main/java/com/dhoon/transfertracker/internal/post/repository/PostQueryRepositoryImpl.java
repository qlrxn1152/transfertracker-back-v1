package com.dhoon.transfertracker.internal.post.repository;

import com.dhoon.transfertracker.internal.post.domain.Post;
import com.dhoon.transfertracker.internal.post.domain.PostJournalist;
import com.dhoon.transfertracker.internal.post.domain.QPostPlayer;
import com.dhoon.transfertracker.internal.post.domain.QPostTeam;
import com.dhoon.transfertracker.internal.post.query.dto.request.PostSearchCondition;
import com.querydsl.core.types.dsl.BooleanExpression;
import com.querydsl.jpa.impl.JPAQuery;
import com.querydsl.jpa.impl.JPAQueryFactory;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
import org.springframework.data.domain.SliceImpl;

import java.util.List;

import static com.dhoon.transfertracker.internal.post.domain.QPost.post;
import static com.dhoon.transfertracker.internal.post.domain.QPostPlayer.*;
import static com.dhoon.transfertracker.internal.post.domain.QPostTeam.*;

@RequiredArgsConstructor
public class PostQueryRepositoryImpl implements PostQueryRepository {

    private final JPAQueryFactory qf;

    @Override
    public Slice<Post> search(PostSearchCondition condition, Pageable pageable) {
        PostJournalist journalist = condition.journalist();
        Boolean transferRelated = condition.transferRelated();
        String keyword = condition.keyword();
        Long playerId = condition.playerId();
        Long teamId = condition.teamId();

        BooleanExpression[] conditions = {
                transferRelatedEq(transferRelated),
                journalistEq(journalist),
                keywordContains(keyword),
                playerIdEq(playerId),
                teamIdEq(teamId)
        };

        int pageSize = pageable.getPageSize();

        JPAQuery<Post> query = qf.selectFrom(post);

        if (playerId != null) {
            query.innerJoin(postPlayer)
                    .on(postPlayer.post.eq(post));
        }

        if (teamId != null) {
            query.innerJoin(postTeam)
                    .on(postTeam.post.eq(post));
        }

        applyOrderBy(query, teamId, playerId);

        List<Post> content = query
                .where(conditions)
                .offset(pageable.getOffset())
                .limit(pageSize + 1L)
                .fetch();

        boolean hasNext = content.size() > pageSize;

        if (hasNext) {
            content = content.subList(0, pageSize);
        }


        return new SliceImpl<>(content, pageable, hasNext);
    }

    private void applyOrderBy(JPAQuery<Post> query, Long teamId, Long playerId) {
        if (teamId != null) {
            query.orderBy(
                    postTeam.postCreatedAt.desc(),
                    postTeam.post.id.desc()
            );
        } else if (playerId != null) {
            query.orderBy(
                    postPlayer.postCreatedAt.desc(),
                    postPlayer.post.id.desc()
            );
        } else {
            query.orderBy(
                    post.contentCreatedAt.desc(),
                    post.id.desc()
            );
        }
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

    private BooleanExpression playerIdEq(Long playerId) {
        return playerId == null ? null : postPlayer.player.id.eq(playerId);
    }

    private BooleanExpression teamIdEq(Long teamId) {
        return teamId == null ? null : postTeam.team.id.eq(teamId);
    }



}
