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

    Optional<Post> findByExternalPostId(String externalPostId);

    boolean existsByExternalPostId(String externalPostId);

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
}
