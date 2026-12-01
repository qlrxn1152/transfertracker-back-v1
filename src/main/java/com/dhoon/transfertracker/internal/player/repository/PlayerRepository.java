package com.dhoon.transfertracker.internal.player.repository;

import com.dhoon.transfertracker.internal.mapping.EntityAliasGenerator;
import com.dhoon.transfertracker.internal.player.domain.Player;
import com.dhoon.transfertracker.internal.team.domain.LeagueCode;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface PlayerRepository extends JpaRepository<Player, Long> {

    @Query("""
            SELECT p FROM Player p
            LEFT JOIN TeamPlayer tp ON tp.player = p
            LEFT JOIN tp.team t
            WHERE (
                :keyWord = ''
                OR LOWER(p.playerName) LIKE LOWER(CONCAT('%', :keyWord, '%'))
                OR LOWER(p.playerNameKo) LIKE LOWER(CONCAT('%', :keyWord, '%'))
            )
            AND (:leagueCode IS NULL OR t.leagueCode = :leagueCode)
            AND (:teamId IS NULL OR t.id = :teamId)
            """)
    Slice<Player> findPlayers(
            @Param("keyWord") String keyWord,
            @Param("leagueCode") LeagueCode leagueCode,
            @Param("teamId") Long teamId,
            Pageable pageable
    );


    Optional<Player> findByApiFootballId(Long apiFootballId);

    Slice<Player> findByPlayerNameContainingIgnoreCase(
            String keyWord,
            Pageable pageable
    );

    Slice<Player> findAllBy(Pageable pageable);

    boolean existsByApiFootballId(Long apiFootballId);


    @Query("""
            select p from Player p
            where p.playerNameKo is null
                or trim(p.playerNameKo) = ''
            order by p.id asc
            """)
    List<Player> findPlayerNameTranslationTargets(Pageable pageable);


    Optional<Player> findByPlayerName(String playerName);


    @Query("""
            select p from Player p
            where lower(p.playerName) = lower(:playerName)
               or lower(p.playerNameKo) = lower(:playerName)
            """)
    List<Player> findAllByAnyDisplayName(
            @Param("playerName") String playerName
    );


    @Query("""
            select tp.player from TeamPlayer tp
            where tp.team.id = :teamId
              and tp.player.id in :playerIds
            """)
    List<Player> findCandidatesOnTeam(
            @Param("teamId") Long teamId,
            @Param("playerIds") Collection<Long> playerIds
    );


    @Query("""
            select distinct t.player from Transfer t
            where t.player.id in :playerIds
              and t.transferDate <= :asOf
              and t.inTeam.id = :teamId
              and not exists (
                  select newer.id from Transfer newer
                  where newer.player = t.player
                    and newer.transferDate <= :asOf
                    and (newer.transferDate > t.transferDate
                      or (newer.transferDate = t.transferDate
                        and newer.inTeam.id <> t.inTeam.id))
              )
            """)
    List<Player> findCandidatesOnHistoricalTeam(
            @Param("teamId") Long teamId,
            @Param("playerIds") Collection<Long> playerIds,
            @Param("asOf") LocalDate asOf
    );


    @Query("""
            select a.aliasName from PlayerAlias a
            where a.player.id = :id
            order by a.id
            """)
    List<String> findReviewAliases(
            @Param("id") Long id,
            Pageable pageable
    );


    @Query("""
            select distinct a.player from PlayerAlias a
            where a.normalizedName like concat(:prefix, '%')
            order by a.player.id
            """)
    List<Player> findReviewPrefix(
            @Param("prefix") String prefix,
            Pageable pageable
    );


    List<Player> findAllByApiFootballIdIn(
            Collection<Long> apiFootballIds
    );


    @Query("""
            select a.player from PlayerAlias a
            where a.normalizedName = :normalizedName
            """)
    List<Player> findAllByAliasKey(
            @Param("normalizedName") String normalizedName
    );


    @Modifying(flushAutomatically = true)
    @Query(value = """
            INSERT INTO player_alias (
                player_id,
                alias_name,
                normalized_name
            )
            VALUES (:id, :name, :key)
            ON DUPLICATE KEY UPDATE alias_id = alias_id
            """, nativeQuery = true)
    int upsertAlias(
            @Param("id") Long id,
            @Param("name") String name,
            @Param("key") String key
    );


    default void registerAliases(Player entity, String... names) {
        if (entity.getId() == null) return;

        EntityAliasGenerator.names(names)
                .forEach((key, name) ->
                        upsertAlias(entity.getId(), name, key));
    }
}