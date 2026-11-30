package com.dhoon.transfertracker.internal.mapping;

import com.dhoon.transfertracker.external.football.client.ApiFootballHttpClient;
import com.dhoon.transfertracker.internal.player.domain.Player;
import com.dhoon.transfertracker.internal.player.repository.PlayerRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.jdbc.core.JdbcTemplate;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class PlayerProfileAliasService {
    private final ApiFootballHttpClient client;
    private final PlayerRepository repository;
    private final JdbcTemplate jdbc;
    private final TransactionTemplate transactions;

    public record Result(int page, int totalPages, int fetchedProfiles, int matchedPlayers,
                         int aliasCandidates, Integer nextPage, boolean completed) {}

    public record SingleResult(long apiFootballId, boolean matchedPlayer, int aliasCandidates) {}

    public SingleResult enrichByApiId(long apiFootballId) {
        if (apiFootballId <= 0) throw new IllegalArgumentException("Invalid player API ID");
        if (!repository.existsByApiFootballId(apiFootballId)) return new SingleResult(apiFootballId, false, 0);
        var profile = client.callExternalPlayerApi(apiFootballId);
        if (profile == null || !profile.isObject() || !profile.path("id").isIntegralNumber()
                || !profile.path("id").canConvertToLong() || profile.path("id").asLong() != apiFootballId
                || !profile.path("name").isString() || profile.path("name").asString().isBlank()) {
            throw new IllegalStateException("Invalid player profile identity");
        }
        return transactions.execute(status -> {
            var existing = repository.findByApiFootballId(apiFootballId);
            if (existing.isEmpty()) return new SingleResult(apiFootballId, false, 0);
            var player = existing.get();
            String fullName = EntityAliasGenerator.fullName(EntityAliasGenerator.text(profile, "firstname"),
                    EntityAliasGenerator.text(profile, "lastname"));
            var aliases = EntityAliasGenerator.names(player.getPlayerName(), player.getPlayerNameKo(),
                    EntityAliasGenerator.text(profile, "name"), fullName,
                    EntityAliasGenerator.shortDisplayName(player.getPlayerName(), fullName));
            aliases.forEach((key, name) -> repository.upsertAlias(player.getId(), name, key));
            return new SingleResult(apiFootballId, true, aliases.size());
        });
    }

    public Result enrich(int page) {
        // Network I/O is intentionally outside the database transaction.
        var profiles = client.callExternalPlayerProfilePage(page);
        return transactions.execute(status -> {
            var ids = profiles.players().stream().map(p -> p.get("id").asLong()).toList();
            var existing = repository.findAllByApiFootballIdIn(ids).stream()
                    .collect(Collectors.toMap(Player::getApiFootballId, Function.identity()));
            List<Object[]> args = new ArrayList<>();
            for (var profile : profiles.players()) {
                Player player = existing.get(profile.get("id").asLong());
                if (player == null) continue;
                String fullName = EntityAliasGenerator.fullName(
                        EntityAliasGenerator.text(profile, "firstname"),
                        EntityAliasGenerator.text(profile, "lastname"));
                EntityAliasGenerator.names(player.getPlayerName(), player.getPlayerNameKo(),
                                EntityAliasGenerator.text(profile, "name"), fullName,
                                EntityAliasGenerator.shortDisplayName(player.getPlayerName(), fullName))
                        .forEach((key, name) -> args.add(new Object[]{player.getId(), name, key}));
            }
            if (!args.isEmpty()) jdbc.batchUpdate("""
                    INSERT INTO player_alias (player_id, alias_name, normalized_name) VALUES (?, ?, ?)
                    ON DUPLICATE KEY UPDATE alias_id = alias_id
                    """, args);
            boolean completed = page >= profiles.totalPages();
            return new Result(page, profiles.totalPages(), profiles.players().size(),
                    existing.size(), args.size(), completed ? null : page + 1, completed);
        });
    }
}
