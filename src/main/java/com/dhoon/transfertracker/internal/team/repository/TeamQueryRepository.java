package com.dhoon.transfertracker.internal.team.repository;

import com.dhoon.transfertracker.internal.team.domain.Team;
import com.dhoon.transfertracker.internal.team.query.dto.request.TeamSearchCondition;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;

public interface TeamQueryRepository {
    Slice<Team> search(TeamSearchCondition condition, Pageable pageable);
}
