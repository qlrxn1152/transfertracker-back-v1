package com.dhoon.transfertracker.internal.resolver;

import com.dhoon.transfertracker.etc.mapping.EntityNameNormalizer;
import com.dhoon.transfertracker.internal.team.domain.Team;
import com.dhoon.transfertracker.internal.team.repository.TeamRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class TeamNameResolver {

    private final TeamRepository teamRepository;

    public List<Team> findCandidates(String name) {
        if (name == null || name.isBlank()) {
            return List.of();
        }

        String strippedName = name.strip();

        List<Team> exactMatches = teamRepository.findAllByAnyDisplayName(strippedName);
        if (!exactMatches.isEmpty()) {
            return exactMatches;
        }

        String normalizedName = EntityNameNormalizer.normalize(strippedName);
        if (normalizedName.isBlank()) {
            return List.of();
        }

        List<Team> aliasMatches = teamRepository.findAllByAliasKey(normalizedName);
        if (!aliasMatches.isEmpty()) {
            return aliasMatches;
        }

        String spacedName = strippedName
                .replaceAll("[-‐-–—]", " ")
                .replaceAll("\\s+", " ");

        if (spacedName.equalsIgnoreCase(strippedName)) {
            return List.of();
        }

        return teamRepository.findAllByAnyDisplayName(spacedName);
    }
}
