package com.dhoon.transfertracker.internal.post.sync.service;

import com.dhoon.transfertracker.internal.player.domain.Player;
import com.dhoon.transfertracker.internal.player.repository.PlayerRepository;
import java.util.List;
import java.util.Optional;

@lombok.extern.slf4j.Slf4j
final class PlayerNameResolver {
    private PlayerNameResolver() {}

    static Optional<Player> resolve(PlayerRepository repository, String name, Long originTeamId, Long postId) {
        String normalized = name.strip();
        List<Player> candidates = repository.findAllByAnyDisplayName(normalized);
        if (candidates.isEmpty()) {
            String key = com.dhoon.transfertracker.internal.mapping.EntityNameNormalizer.normalize(normalized);
            if (!key.isBlank()) candidates = repository.findAllByAliasKey(key);
        }
        if (candidates.isEmpty()) {
            String abbreviation = abbreviate(normalized);
            if (abbreviation == null) {
                log.warn("entity_mapping_failure type=PLAYER postId={} reason=NOT_FOUND name={}", postId, normalized);
                return Optional.empty();
            }
            candidates = repository.findAllByAnyDisplayName(abbreviation);
        }
        if (candidates.size() == 1) return Optional.of(candidates.getFirst());
        if (candidates.size() > 1 && originTeamId != null) {
            var ids = candidates.stream().map(Player::getId).toList();
            var contextual = repository.findCandidatesOnTeam(originTeamId, ids);
            if (contextual.size() == 1) return Optional.of(contextual.getFirst());
        }
        log.warn("entity_mapping_failure type=PLAYER postId={} reason={} name={} candidateCount={} originTeamId={}",
                postId, candidates.isEmpty() ? "NOT_FOUND" : "AMBIGUOUS", normalized, candidates.size(), originTeamId);
        return Optional.empty();
    }

    static String abbreviate(String name) {
        // Only two-part Latin names; never guess multipart surnames or expand initials.
        if (!name.matches("[\\p{IsLatin}]+(?:[-'’][\\p{IsLatin}]+)* [\\p{IsLatin}]+(?:[-'’][\\p{IsLatin}]+)*")) return null;
        int space = name.indexOf(' ');
        return name.substring(0, 1) + ". " + name.substring(space + 1);
    }
}
