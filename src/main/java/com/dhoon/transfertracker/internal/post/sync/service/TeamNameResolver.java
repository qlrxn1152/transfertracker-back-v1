package com.dhoon.transfertracker.internal.post.sync.service;

import com.dhoon.transfertracker.internal.mapping.EntityNameNormalizer;
import com.dhoon.transfertracker.internal.team.domain.Team;
import com.dhoon.transfertracker.internal.team.repository.TeamRepository;
import java.util.List;
import java.util.Optional;

final class TeamNameResolver {
    private TeamNameResolver() {}

    static List<Team> candidates(TeamRepository repository, String name) {
        var exact = repository.findAllByAnyDisplayName(name.strip());
        if (!exact.isEmpty()) return exact;
        String key = EntityNameNormalizer.normalize(name);
        if (key.isBlank()) return List.of();
        var aliases = repository.findAllByAliasKey(key);
        if (!aliases.isEmpty()) return aliases;
        String spaced = name.strip().replaceAll("[-‐‑–—]", " ").replaceAll("\\s+", " ");
        return spaced.equals(name.strip()) ? List.of() : repository.findAllByAnyDisplayName(spaced);
    }
}
