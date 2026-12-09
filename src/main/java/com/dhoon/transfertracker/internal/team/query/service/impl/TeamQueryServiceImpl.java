package com.dhoon.transfertracker.internal.team.query.service.impl;

import com.dhoon.transfertracker.global.exception.InvalidPageException;
import com.dhoon.transfertracker.internal.post.query.dto.response.PostTeamDetailResponse;
import com.dhoon.transfertracker.internal.post.query.dto.response.PostsResponseDto;
import com.dhoon.transfertracker.internal.post.repository.PostTeamRepository;
import com.dhoon.transfertracker.internal.team.domain.LeagueCode;
import com.dhoon.transfertracker.internal.team.domain.Team;
import com.dhoon.transfertracker.internal.team.exception.InvalidLeagueCodeValueException;
import com.dhoon.transfertracker.internal.team.exception.InvalidTeamIdException;
import com.dhoon.transfertracker.internal.team.exception.NotFoundTeamException;
import com.dhoon.transfertracker.internal.team.query.dto.request.TeamSearchCondition;
import com.dhoon.transfertracker.internal.team.query.dto.response.TeamDetailResponse;
import com.dhoon.transfertracker.internal.team.query.dto.response.TeamItemResponse;
import com.dhoon.transfertracker.internal.team.query.dto.response.TeamListResponse;
import com.dhoon.transfertracker.internal.team.query.service.TeamQueryService;
import com.dhoon.transfertracker.internal.team.repository.TeamRepository;
import com.dhoon.transfertracker.internal.teamplayer.query.dto.response.TeamPlayerItemResponse;
import com.dhoon.transfertracker.internal.teamplayer.query.dto.response.TeamPlayersResponse;
import com.dhoon.transfertracker.internal.teamplayer.repository.TeamPlayerRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Slice;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@RequiredArgsConstructor
@Slf4j
@Transactional(readOnly = true)
@Service
public class TeamQueryServiceImpl implements TeamQueryService {

    private final TeamRepository teamRepository;
    private final TeamPlayerRepository teamPlayerRepository;
    private final PostTeamRepository postTeamRepository;

    @Override
    public TeamListResponse searchTeam(TeamSearchCondition condition, int page) {
        validateLeagueCode(condition.leagueCode());
        validatePage(page);

        Slice<TeamItemResponse> slice = teamRepository.search(condition, PageRequest.of(page, 20))
                .map(TeamItemResponse::of);

        return TeamListResponse.of(slice);
    }

    @Override
    public TeamItemResponse getTeam(Long teamId) {
        validateTeamId(teamId);

        Team team = findTeamOrThrow(teamId);
        return TeamItemResponse.of(team);
    }

    @Override
    public TeamDetailResponse getTeamInfo(Long teamId, int page) {
        validatePage(page);

        TeamItemResponse teamDetail = getTeam(teamId);
        TeamPlayersResponse teamPlayer = getTeamPlayers(teamId);
        PostsResponseDto posts = getTeamPosts(teamId, page);

        return new TeamDetailResponse(teamDetail, teamPlayer, posts);
    }












    // ============================================================================================================= //

    private TeamPlayersResponse getTeamPlayers(Long teamId) {
        List<TeamPlayerItemResponse> teamPlayers = teamPlayerRepository.findAllByTeamIdWithPlayer(teamId).stream()
                .map(TeamPlayerItemResponse::of)
                .toList();
        return TeamPlayersResponse.of(teamPlayers);
    }

    private PostsResponseDto getTeamPosts(Long teamId, int page) {
        Slice<PostTeamDetailResponse> teamPosts = postTeamRepository.findAllByTeamId(teamId, PageRequest.of(page, 20))
                .map(PostTeamDetailResponse::of);
        return PostsResponseDto.of(teamPosts);
    }








    // ============================================================================================================= //

    private void validatePage(int page) {
        if (page < 0) {
            throw new InvalidPageException();
        }
    }

    private void validateTeamId(Long teamId) {
        if (teamId == null || teamId <= 0L) {
            throw new InvalidTeamIdException();
        }
    }

    private void validateLeagueCode(LeagueCode leagueCode) {
        if (leagueCode != null && !leagueCode.isDomesticLeague()) {
            throw new InvalidLeagueCodeValueException();
        }
    }

    // ============================================================================================================= //

    private Team findTeamOrThrow(Long teamId) {
        return teamRepository.findById(teamId)
                .orElseThrow(NotFoundTeamException::new);
    }

    // ============================================================================================================= //





}
