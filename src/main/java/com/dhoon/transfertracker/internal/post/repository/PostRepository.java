package com.dhoon.transfertracker.internal.post.repository;

import com.dhoon.transfertracker.internal.post.domain.Post;
import com.dhoon.transfertracker.internal.post.domain.PostJournalist;
import com.dhoon.transfertracker.internal.post.domain.PostSyncStatusType;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface PostRepository extends JpaRepository<Post, Long> {

    @Query("""
            select p from Post p where p.id > :cursor
              and (p.contextAnalysisStatus is null or p.contextAnalysisStatus <> 'COMPLETED')
              and not exists (select 1 from PostSyncStatus s where s.post = p and s.currentStepStatus <> :completed)
            order by p.id
            """)
    List<Post> findNewsAnalysisTargets(@Param("cursor") long cursor,
            @Param("completed") PostSyncStatusType completed, Pageable pageable);

    @Query("""
            select p from Post p where p.id > :cursor
              and not exists (select 1 from PostSyncStatus s where s.post = p and s.currentStepStatus <> :completed)
            order by p.id
            """)
    List<Post> findNewsRefreshTargets(@Param("cursor") long cursor,
            @Param("completed") PostSyncStatusType completed, Pageable pageable);

    @org.springframework.data.jpa.repository.Modifying
    @Query(value = """
            INSERT INTO post_player (player_id, post_id, created_at, post_created_at)
            SELECT :playerId, p.post_id, CURRENT_TIMESTAMP(6), p.content_created_at
            FROM post p WHERE p.post_id = :postId
            ON DUPLICATE KEY UPDATE post_player_id = post_player_id
            """, nativeQuery = true)
    int linkContextPlayer(@Param("postId") Long postId, @Param("playerId") Long playerId);

    @org.springframework.data.jpa.repository.Modifying
    @Query(value = """
            INSERT INTO post_team (team_id, post_id, created_at, post_created_at)
            SELECT :teamId, p.post_id, CURRENT_TIMESTAMP(6), p.content_created_at
            FROM post p WHERE p.post_id = :postId
            ON DUPLICATE KEY UPDATE post_team_id = post_team_id
            """, nativeQuery = true)
    int linkContextTeam(@Param("postId") Long postId, @Param("teamId") Long teamId);

    @Query("""
            select p.id from Post p where p.id > :cursor
              and p.contextAnalysisStatus = 'COMPLETED'
              and exists (select 1 from PostTransferContext c where c.postId = p.id)
              and not exists (select 1 from PostSyncStatus s where s.post = p and s.currentStepStatus <> :completed)
            order by p.id
            """)
    List<Long> findContextLinkTargets(@Param("cursor") long cursor,
            @Param("completed") PostSyncStatusType completed, Pageable pageable);

    @Query("""
            select p.id from Post p where p.id > :cursor
              and p.contextAnalysisStatus = 'COMPLETED'
              and exists (select 1 from PostTransferContext c where c.postId = p.id
                  and c.playerId is null and c.fromTeamId is not null)
              and not exists (select 1 from PostSyncStatus s where s.post = p and s.currentStepStatus <> :completed)
            order by p.id
            """)
    List<Long> findMissingContextPlayerTargets(@Param("cursor") long cursor,
            @Param("completed") PostSyncStatusType completed, Pageable pageable);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Post p where p.id = :id")
    Optional<Post> findLockedById(@Param("id") Long id);

    @Query("""
            select p from Post p
            where p.id > :afterPostId and p.transferRelated = true
              and (p.transferPlayerId is null or
                  ((p.transferStage is null or p.transferStage <> 'CONTRACT_EXTENSION')
                    and (p.transferFromTeamId is null or p.transferToTeamId is null or p.transferStage is null)))
              and not exists (select 1 from PostSyncStatus s where s.post = p
                  and s.currentStepStatus <> :completed)
            order by p.id asc
            """)
    List<Post> findTransferPreviewBackfillTargets(@Param("afterPostId") Long afterPostId,
            @Param("completed") PostSyncStatusType completed, Pageable pageable);

    @Query(value = """
            SELECT p.* FROM post p
            WHERE p.post_id > :cursor AND p.is_transfer_related = 1
              AND EXISTS (SELECT 1 FROM entity_mapping_failure f
                  WHERE f.post_id = p.post_id AND f.resolved_at IS NULL)
              AND (p.transfer_player_id IS NULL OR
                  ((p.transfer_stage IS NULL OR p.transfer_stage <> 'CONTRACT_EXTENSION')
                   AND (p.transfer_from_team_id IS NULL OR p.transfer_to_team_id IS NULL OR p.transfer_stage IS NULL)))
            ORDER BY p.post_id ASC LIMIT :size
            """, nativeQuery = true)
    List<Post> findFailedPreviewTargets(@Param("cursor") long cursor, @Param("size") int size);

    Optional<Post> findByExternalPostId(String externalPostId);

    boolean existsByExternalPostId(String externalPostId);

    @Query("""
        select p from Post p where
        (p.contextAnalysisStatus = 'COMPLETED' and p.newsType in :types)
        or ((p.contextAnalysisStatus is null or p.contextAnalysisStatus <> 'COMPLETED' or p.newsType is null)
            and p.transferRelated = true)
        """)
    Page<Post> findTransferNews(@Param("types") java.util.Collection<com.dhoon.transfertracker.internal.post.domain.PostNewsType> types, Pageable pageable);

    Page<Post> findAllByJournalist(PostJournalist journalist, Pageable pageable);

    Page<Post> findAllByContentContainingIgnoreCase(String keyword, Pageable pageable);

    @Query("""
            select p
            from Post p
            where p.id > :afterPostId
              and not exists (select 1 from PostTeam pt where pt.post = p)
              and not exists (select 1 from PostPlayer pp where pp.post = p)
            order by p.id asc
            """)
    List<Post> findMappingBackfillTargets(@Param("afterPostId") Long afterPostId, Pageable pageable);
    @org.springframework.data.jpa.repository.Modifying
    @Query(value = """
            INSERT INTO entity_mapping_failure
                (post_id, entity_type, normalized_name, extracted_name, reason, candidate_count)
            VALUES (:postId, :type, :key, :name, :reason, :count)
            ON DUPLICATE KEY UPDATE reason = :reason, candidate_count = :count,
                attempts = attempts + 1, last_seen_at = CURRENT_TIMESTAMP(6), resolved_at = NULL
            """, nativeQuery = true)
    int recordMappingFailure(@Param("postId") Long postId, @Param("type") String type,
            @Param("key") String key, @Param("name") String name, @Param("reason") String reason,
            @Param("count") int count);

    @org.springframework.data.jpa.repository.Modifying
    @Query(value = """
            UPDATE entity_mapping_failure SET resolved_at = CURRENT_TIMESTAMP(6)
            WHERE post_id = :postId AND entity_type = :type AND normalized_name = :key AND resolved_at IS NULL
            """, nativeQuery = true)
    int markMappingResolved(@Param("postId") Long postId, @Param("type") String type, @Param("key") String key);
}
