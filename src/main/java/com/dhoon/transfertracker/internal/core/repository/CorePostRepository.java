package com.dhoon.transfertracker.internal.core.repository;

import com.dhoon.transfertracker.internal.core.domain.ClassificationStatus;
import com.dhoon.transfertracker.internal.core.domain.CorePost;
import com.dhoon.transfertracker.internal.post.domain.PostJournalist;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;

public interface CorePostRepository extends JpaRepository<CorePost, Long>, CorePostQueryRepository {

    Optional<CorePost> findByExternalPostId(String externalPostId);

    boolean existsByExternalPostId(String externalPostId);

    @Query("""
    SELECT p.externalPostId FROM CorePost p
    WHERE p.externalPostId IN :externalPostIds
    """)
    Set<String> findExistingExternalPostIds(Collection<String> externalPostIds);

    @Query("""
    SELECT p.id FROM CorePost p
    WHERE p.classificationStatus in :statuses
    AND p.contentCreatedAt <= :cutoff
    ORDER BY p.id ASC
    """)
    List<Long> findClassificationRecoveryTargets(Collection<ClassificationStatus> statuses, Instant cutoff, Pageable pageable);

}
