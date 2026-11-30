package com.dhoon.transfertracker.internal.post.sync.service;

import com.dhoon.transfertracker.external.football.client.ApiFootballHttpClient;
import com.dhoon.transfertracker.internal.mapping.EntityAliasGenerator;
import com.dhoon.transfertracker.internal.mapping.EntityNameNormalizer;
import com.dhoon.transfertracker.internal.player.sync.dto.PlayerSyncData;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;

import java.time.LocalDate;
import java.util.*;

@Component
@RequiredArgsConstructor
public class ExternalContextPlayerResolver {
    private final ApiFootballHttpClient football;

    public Optional<PlayerSyncData> resolve(String name, Long originApiId, LocalDate asOf,
            Map<String, List<JsonNode>> searches, Map<Long, JsonNode> histories) {
        if (name == null || originApiId == null || asOf == null
                || !name.strip().matches("[\\p{IsLatin}]+(?:[-'’][\\p{IsLatin}]+)*(?:\\s+[\\p{IsLatin}]+(?:[-'’][\\p{IsLatin}]+)*)+")) return Optional.empty();
        String[] words = name.strip().split("\\s+");
        String surname = words[words.length - 1];
        if (surname.length() < 3) return Optional.empty();
        String key = EntityNameNormalizer.normalize(name);
        var candidates = searches.computeIfAbsent(surname.toLowerCase(Locale.ROOT), ignored -> football.searchPlayerProfiles(surname));
        var matching = candidates.stream().filter(p -> aliases(p).containsKey(key)).toList();
        if (matching.isEmpty() || matching.size() > 5) return Optional.empty();
        var verified = new ArrayList<PlayerSyncData>();
        for (var p : matching) {
            long id = p.path("id").asLong();
            if (id <= 0) return Optional.empty();
            var history = histories.computeIfAbsent(id, football::callExternalPlayerTransferApi);
            if (history == null) return Optional.empty();
            var club = clubOnDate(history, id, asOf);
            // An incomplete history for a competing exact-name candidate is not negative evidence.
            if (club.isEmpty()) return Optional.empty();
            if (club.get().equals(originApiId)) {
                String display = EntityAliasGenerator.text(p, "name");
                if (display == null || display.isBlank() || display.length() > 255) return Optional.empty();
                verified.add(new PlayerSyncData(id, display, fullName(p)));
            }
        }
        return verified.size() == 1 ? Optional.of(verified.getFirst()) : Optional.empty();
    }

    static Map<String, String> aliases(JsonNode p) {
        String display = EntityAliasGenerator.text(p, "name");
        String full = fullName(p);
        return EntityAliasGenerator.names(display, full, EntityAliasGenerator.shortDisplayName(display, full));
    }

    private static String fullName(JsonNode p) {
        return EntityAliasGenerator.fullName(EntityAliasGenerator.text(p, "firstname"), EntityAliasGenerator.text(p, "lastname"));
    }

    static Optional<Long> clubOnDate(JsonNode root, long playerId, LocalDate asOf) {
        var errors = root.path("errors");
        var response = root.path("response");
        if ((!errors.isArray() && !errors.isObject()) || !errors.isEmpty()
                || !response.isArray() || response.size() != 1) return Optional.empty();
        var entry = response.get(0);
        if (entry.path("player").path("id").asLong() != playerId || !entry.path("transfers").isArray()) return Optional.empty();
        LocalDate latest = null;
        Set<Long> clubs = new HashSet<>();
        for (var t : entry.path("transfers")) {
            LocalDate date;
            try { date = LocalDate.parse(t.path("date").asString()); }
            catch (RuntimeException ex) { return Optional.empty(); }
            if (date.isAfter(asOf)) continue;
            var id = t.path("teams").path("in").path("id");
            if (!id.isIntegralNumber() || !id.canConvertToLong() || id.asLong() <= 0) return Optional.empty();
            if (latest == null || date.isAfter(latest)) {
                latest = date; clubs.clear();
            }
            if (date.equals(latest)) clubs.add(id.asLong());
        }
        return clubs.size() == 1 ? Optional.of(clubs.iterator().next()) : Optional.empty();
    }
}
