package com.dhoon.transfertracker.internal.team.query.service;

import com.dhoon.transfertracker.internal.team.query.dto.request.TeamSearchCondition;
import com.dhoon.transfertracker.internal.team.query.dto.response.TeamDetailResponse;
import com.dhoon.transfertracker.internal.team.query.dto.response.TeamItemResponse;
import com.dhoon.transfertracker.internal.team.query.dto.response.TeamListResponse;
import org.springframework.data.domain.Pageable;

public interface TeamQueryService {

    TeamListResponse searchTeam(TeamSearchCondition condition, int page);

    TeamDetailResponse getTeamInfo(Long teamId, int page);

    TeamItemResponse getTeam(Long teamId);
}
