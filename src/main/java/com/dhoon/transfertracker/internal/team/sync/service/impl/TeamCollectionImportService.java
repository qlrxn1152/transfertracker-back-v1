package com.dhoon.transfertracker.internal.team.sync.service.impl;

import com.dhoon.transfertracker.internal.team.domain.Team;
import com.dhoon.transfertracker.internal.team.domain.LeagueCode;
import com.dhoon.transfertracker.internal.team.repository.TeamRepository;
import com.dhoon.transfertracker.internal.team.sync.dto.request.TeamCollectionImportItem;
import com.dhoon.transfertracker.internal.team.sync.dto.request.TeamCollectionImportRequest;
import com.dhoon.transfertracker.internal.team.sync.dto.response.TeamCollectionImportResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

@Service
@RequiredArgsConstructor
@Transactional
public class TeamCollectionImportService {

    private final TeamRepository teamRepository;

    public TeamCollectionImportResponse importTeams(TeamCollectionImportRequest request) {
        int created = 0;
        int updated = 0;
        int skippedNational = 0;

        for (TeamCollectionImportItem item : request.teams()) {
            if (Boolean.TRUE.equals(item.national())) {
                skippedNational++;
                continue;
            }
            Optional<Team> existingTeam = teamRepository
                    .findByApiFootballId(item.apiFootballId());

            Team team = existingTeam.orElseGet(() ->
                    teamRepository.save(
                            Team.createTeam(
                                    item.teamName(),
                                    item.apiFootballId()
                            )
                    )
            );

            if (existingTeam.isEmpty()) {
                created++;
            } else {
                updated++;
            }

            team.updateTeamMetadata(item.country(), item.national());
            team.assignCollectionLeague(item.collectionLeagueCode());

            LeagueCode.fromCollectionLeague(item.collectionLeagueCode())
                    .filter(LeagueCode::isDomesticLeague)
                    .ifPresent(team::assignTeamLeague);
        }

        return new TeamCollectionImportResponse(
                request.teams().size(),
                created,
                updated,
                skippedNational
        );
    }
}
