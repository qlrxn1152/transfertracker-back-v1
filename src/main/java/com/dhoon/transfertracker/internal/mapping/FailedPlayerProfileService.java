package com.dhoon.transfertracker.internal.mapping;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import java.util.List;
import java.util.LinkedHashSet;
import java.util.ArrayList;

@Service
@RequiredArgsConstructor
public class FailedPlayerProfileService {
    private final JdbcTemplate jdbc;
    private final PlayerProfileAliasService profiles;

    public record Candidate(long apiFootballId, String extractedName) {}
    public record Result(List<Candidate> candidates, int attempted, int enriched, boolean dryRun) {}

    public Result enrich(int requestedLimit, boolean dryRun) {
        int limit = Math.clamp(requestedLimit, 1, 25);
        var failures = jdbc.queryForList("""
                SELECT extracted_name FROM entity_mapping_failure
                WHERE entity_type = 'PLAYER' AND resolved_at IS NULL
                GROUP BY extracted_name ORDER BY COUNT(*) DESC, extracted_name LIMIT 100
                """, String.class);
        var candidates = new ArrayList<Candidate>();
        var seen = new LinkedHashSet<Long>();
        for (String name : failures) {
            String key = EntityNameNormalizer.normalize(name);
            String[] words = name.strip().split("\\s+");
            String abbreviated = words.length == 2 && name.matches("[\\p{IsLatin} .’'-]+")
                    ? EntityNameNormalizer.normalize(words[0].substring(0, 1) + ". " + words[1]) : key;
            var ids = jdbc.queryForList("""
                    SELECT DISTINCT p.api_football_id
                    FROM player_alias a JOIN player p ON p.player_id = a.player_id
                    WHERE a.normalized_name IN (?, ?) AND p.api_football_id > 0
                    ORDER BY p.api_football_id LIMIT 26
                    """, Long.class, key, abbreviated);
            // Do not arbitrarily sample highly ambiguous names or split a candidate group.
            if (ids.size() > 25) continue;
            var fresh = ids.stream().filter(id -> !seen.contains(id)).toList();
            if (fresh.size() > limit - candidates.size()) continue;
            for (long id : fresh) {
                seen.add(id);
                candidates.add(new Candidate(id, name));
            }
            if (candidates.size() == limit) break;
        }
        int attempted = 0, enriched = 0;
        if (!dryRun) {
            for (var candidate : candidates) {
                attempted++;
                if (profiles.enrichByApiId(candidate.apiFootballId()).matchedPlayer()) enriched++;
            }
        }
        return new Result(List.copyOf(candidates), attempted, enriched, dryRun);
    }
}
