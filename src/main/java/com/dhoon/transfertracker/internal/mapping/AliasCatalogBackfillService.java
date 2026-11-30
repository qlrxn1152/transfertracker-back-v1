package com.dhoon.transfertracker.internal.mapping;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
public class AliasCatalogBackfillService {
    private final JdbcTemplate jdbc;

    public enum Kind { PLAYER, TEAM }

    public record Result(int targetedEntities, int aliasCandidates, long nextAfterId, boolean completed) {}
    private record NameRow(long id, String name, String koreanName) {}

    @Transactional
    public Result backfill(Kind kind, Long afterId, Integer batchSize) {
        long cursor = afterId == null ? 0 : Math.max(0, afterId);
        int size = batchSize == null ? 1000 : Math.clamp(batchSize, 1, 2000);
        // All interpolated identifiers come exclusively from the enum, never request text.
        String table = kind == Kind.PLAYER ? "player" : "team";
        var rows = jdbc.query("SELECT " + table + "_id, " + table + "_name, " + table
                + "_name_ko FROM " + table + " WHERE " + table + "_id > ? ORDER BY "
                + table + "_id LIMIT ?", (rs, i) -> new NameRow(rs.getLong(1), rs.getString(2), rs.getString(3)),
                cursor, size + 1);
        boolean completed = rows.size() <= size;
        var targets = completed ? rows : rows.subList(0, size);
        List<Object[]> args = new ArrayList<>();
        for (var row : targets) {
            EntityAliasGenerator.names(row.name(), row.koreanName())
                    .forEach((key, name) -> args.add(new Object[]{row.id(), name, key}));
        }
        if (!args.isEmpty()) {
            jdbc.batchUpdate("INSERT INTO " + table + "_alias (" + table
                    + "_id, alias_name, normalized_name) VALUES (?, ?, ?) "
                    + "ON DUPLICATE KEY UPDATE alias_id = alias_id", args);
        }
        return new Result(targets.size(), args.size(),
                targets.isEmpty() ? cursor : targets.getLast().id(), completed);
    }
}
