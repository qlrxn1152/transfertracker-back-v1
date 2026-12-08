package com.dhoon.transfertracker.internal.team.repository;

import com.dhoon.transfertracker.etc.mapping.EntityAliasGenerator;
import com.dhoon.transfertracker.internal.team.domain.LeagueCode;
import com.dhoon.transfertracker.internal.team.domain.Team;
import com.dhoon.transfertracker.internal.team.domain.TeamCollectionLeague;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface TeamRepository extends JpaRepository<Team, Long>, TeamQueryRepository {

    // 이름 기반
    @Query("""
    SELECT t FROM Team t
    WHERE LOWER(t.teamName) = LOWER(:teamName)
    OR    LOWER(t.teamNameKo) = LOWER(:teamName)
    """)
    List<Team> findAllByAnyDisplayName(String teamName);








    // ====================================================================================

    // API ID 기준
    Optional<Team> findByApiFootballId(Long apiFootballId);
    List<Team> findAllByApiFootballIdIn(Collection<Long> apiFootballIds);

    // 리그 기반
    List<Team> findAllByLeagueCode(LeagueCode leagueCode);
    List<Team> findAllByLeagueCodeIsNotNull();



    @Query("select a.aliasName from TeamAlias a where a.team.id = :id order by a.id")
    List<String> findReviewAliases(@org.springframework.data.repository.query.Param("id") Long id,
                                  org.springframework.data.domain.Pageable pageable);

    @Query("select distinct a.team from TeamAlias a where a.normalizedName like concat(:prefix, '%') order by a.team.id")
    List<Team> findReviewPrefix(@org.springframework.data.repository.query.Param("prefix") String prefix,
                                org.springframework.data.domain.Pageable pageable);

    List<Team> findByTeamNameContainingIgnoreCase(String name, org.springframework.data.domain.Pageable pageable);

    @Query("select a.team from TeamAlias a where a.normalizedName = :normalizedName")
    List<Team> findAllByAliasKey(@org.springframework.data.repository.query.Param("normalizedName") String normalizedName);
    @org.springframework.data.jpa.repository.Modifying(flushAutomatically = true)
    @Query(value = "INSERT INTO team_alias (team_id, alias_name, normalized_name) VALUES (:id, :name, :key) ON DUPLICATE KEY UPDATE alias_id = alias_id", nativeQuery = true)
    int upsertAlias(@org.springframework.data.repository.query.Param("id") Long id,
                    @org.springframework.data.repository.query.Param("name") String name,
                    @org.springframework.data.repository.query.Param("key") String key);

    default void registerAliases(Team entity, String... names) {
        if (entity.getId() == null) return;
        EntityAliasGenerator.names(names)
                .forEach((key, name) -> upsertAlias(entity.getId(), name, key));
    }
}
