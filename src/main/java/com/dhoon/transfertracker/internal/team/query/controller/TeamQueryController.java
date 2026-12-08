package com.dhoon.transfertracker.internal.team.query.controller;

import com.dhoon.transfertracker.internal.team.query.dto.request.TeamSearchCondition;
import com.dhoon.transfertracker.internal.team.query.dto.response.TeamDetailResponse;
import com.dhoon.transfertracker.internal.team.query.dto.response.TeamItemResponse;
import com.dhoon.transfertracker.internal.team.query.dto.response.TeamListResponse;
import com.dhoon.transfertracker.internal.team.query.service.TeamQueryService;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@Slf4j
@RequiredArgsConstructor
@RequestMapping("/api/teams")
public class TeamQueryController {

    private final TeamQueryService teamQueryService;

    @GetMapping
    public ResponseEntity<TeamListResponse> getTeams(TeamSearchCondition condition, @Min(0) @RequestParam(defaultValue = "0") int page) {
        TeamListResponse response = teamQueryService.searchTeam(condition, page);

        return ResponseEntity.ok(response);
    }

    @GetMapping("/{teamId}")
    public ResponseEntity<TeamItemResponse> getTeam(@PathVariable Long teamId) {
        TeamItemResponse response = teamQueryService.getTeam(teamId);

        return ResponseEntity.ok(response);
    }


    // 팀 상세페이지
    @GetMapping("/{teamId}/detail")
    public ResponseEntity<TeamDetailResponse> getTeamInfo(@PathVariable @Positive Long teamId, @Min(0) @RequestParam(defaultValue = "0") int page) {
        TeamDetailResponse response = teamQueryService.getTeamInfo(teamId, page);

        return ResponseEntity.ok(response);
    }

}
