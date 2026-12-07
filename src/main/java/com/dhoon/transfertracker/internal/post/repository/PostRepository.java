package com.dhoon.transfertracker.internal.post.repository;

import com.dhoon.transfertracker.internal.post.domain.ClassificationStatus;
import com.dhoon.transfertracker.internal.post.domain.Post;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;

public interface PostRepository extends JpaRepository<Post, Long>, PostQueryRepository {

    Optional<Post> findByExternalPostId(String externalPostId);

    boolean existsByExternalPostId(String externalPostId);

    @Query("""
    SELECT p.externalPostId FROM Post p
    WHERE p.externalPostId IN :externalPostIds
    """)
    Set<String> findExistingExternalPostIds(Collection<String> externalPostIds);

    @Query("""
    SELECT p.id FROM Post p
    WHERE p.classificationStatus in :statuses
    AND p.contentCreatedAt <= :cutoff
    ORDER BY p.id ASC
    """)
    List<Long> findClassificationRecoveryTargets(Collection<ClassificationStatus> statuses, Instant cutoff, Pageable pageable);


}
