package com.dhoon.transfertracker.internal.team.repository;

import com.dhoon.transfertracker.internal.team.domain.LeagueCode;
import com.dhoon.transfertracker.internal.team.domain.Team;
import com.dhoon.transfertracker.internal.team.query.dto.request.TeamSearchCondition;
import com.querydsl.core.types.dsl.BooleanExpression;
import com.querydsl.jpa.impl.JPAQueryFactory;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
import org.springframework.data.domain.SliceImpl;
import org.springframework.stereotype.Component;
import org.springframework.stereotype.Repository;

import java.util.List;

import static com.dhoon.transfertracker.internal.team.domain.QTeam.*;

@RequiredArgsConstructor
public class TeamQueryRepositoryImpl implements TeamQueryRepository{

    private final JPAQueryFactory qf;

    @Override
    public Slice<Team> search(TeamSearchCondition condition, Pageable pageable) {
        String keyword = condition.keyword();
        LeagueCode leagueCode = condition.leagueCode();
        Long teamId = condition.teamId();

        BooleanExpression[] conditions = {
                keywordContains(keyword),
                teamIdEq(teamId),
                leagueCodeEq(leagueCode)
        };

        int pageSize = pageable.getPageSize();

        List<Team> content = qf.selectFrom(team)
                .where(conditions)
                .offset(pageable.getOffset())
                .limit(pageSize + 1L)
                .orderBy(team.teamNameKo.coalesce(team.teamName).asc(), team.id.asc())
                .fetch();

        boolean hasNext = content.size() > pageSize;

        if (hasNext) {
            content = content.subList(0, pageSize);
        }

        return new SliceImpl<>(content, pageable, hasNext);
    }

    private BooleanExpression keywordContains(String keyword) {
        return keyword == null || keyword.isBlank()
                ? null
                : team.teamName.containsIgnoreCase(keyword.strip())
                    .or(team.teamNameKo.containsIgnoreCase(keyword.strip()));
    }

    private BooleanExpression teamIdEq(Long teamId) {
        return teamId == null ? null : team.id.eq(teamId);
    }

    private BooleanExpression leagueCodeEq(LeagueCode leagueCode) {
        return leagueCode == null ? null : team.leagueCode.eq(leagueCode);
    }



}
