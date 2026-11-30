package com.dhoon.transfertracker.internal.post.sync.service;

import com.dhoon.transfertracker.internal.player.domain.Player;
import com.dhoon.transfertracker.internal.player.repository.PlayerRepository;
import java.util.List;
import java.util.Optional;

@lombok.extern.slf4j.Slf4j
final class PlayerNameResolver {
    private PlayerNameResolver() {}

    record Resolution(Optional<Player> player, String reason, int candidateCount) {
        static Resolution matched(Player player, int count) {
            return new Resolution(Optional.of(player), null, count);
        }
        static Resolution failed(String reason, int count) {
            return new Resolution(Optional.empty(), reason, count);
        }
    }

    static Resolution resolve(PlayerRepository repository, String name, Long originTeamId, Long postId, java.time.LocalDate asOf) {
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
                return Resolution.failed("NOT_FOUND", 0);
            }
            candidates = repository.findAllByAnyDisplayName(abbreviation);
            if (candidates.isEmpty()) candidates = repository.findAllByAliasKey(
                    com.dhoon.transfertracker.internal.mapping.EntityNameNormalizer.normalize(abbreviation));
        }
        if (candidates.size() == 1) return Resolution.matched(candidates.getFirst(), 1);
        if (candidates.size() > 1 && originTeamId != null) {
            var ids = candidates.stream().map(Player::getId).toList();
            var contextual = repository.findCandidatesOnTeam(originTeamId, ids);
            if (contextual.size() == 1) return Resolution.matched(contextual.getFirst(), candidates.size());
            if (contextual.isEmpty() && asOf != null) {
                var historical = repository.findCandidatesOnHistoricalTeam(originTeamId, ids, asOf);
                if (historical.size() == 1) return Resolution.matched(historical.getFirst(), candidates.size());
                if (historical.size() > 1) return Resolution.failed("AMBIGUOUS", candidates.size());
            }
            if (contextual.isEmpty()) return Resolution.failed("CONTEXT_MISMATCH", candidates.size());
        }
        log.warn("entity_mapping_failure type=PLAYER postId={} reason={} name={} candidateCount={} originTeamId={}",
                postId, candidates.isEmpty() ? "NOT_FOUND" : "AMBIGUOUS", normalized, candidates.size(), originTeamId);
        return Resolution.failed(candidates.isEmpty() ? "NOT_FOUND" : "AMBIGUOUS", candidates.size());
    }

    static String abbreviate(String name) {
        // Only two-part Latin names; never guess multipart surnames or expand initials.
        if (!name.matches("[\\p{IsLatin}]+(?:[-'’][\\p{IsLatin}]+)* [\\p{IsLatin}]+(?:[-'’][\\p{IsLatin}]+)*")) return null;
        int space = name.indexOf(' ');
        return name.substring(0, 1) + ". " + name.substring(space + 1);
    }
}
