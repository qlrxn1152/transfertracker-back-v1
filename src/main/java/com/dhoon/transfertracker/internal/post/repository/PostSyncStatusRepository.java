package com.dhoon.transfertracker.internal.post.repository;

import com.dhoon.transfertracker.internal.post.domain.PostSyncStatus;
import com.dhoon.transfertracker.internal.post.domain.PostSyncStatusType;
import com.dhoon.transfertracker.internal.post.domain.PostSyncStep;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;

import java.time.LocalDateTime;
import java.util.Optional;

public interface PostSyncStatusRepository extends JpaRepository<PostSyncStatus, Long> {

    Optional<PostSyncStatus> findByPostId(Long postId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from PostSyncStatus s where s.post.id = :postId")
    Optional<PostSyncStatus> findLockedByPostId(@Param("postId") Long postId);

    @Query("""
            select s.post.id from PostSyncStatus s
            where s.currentStep = :step
              and ((s.currentStepStatus = :pending)
                or (s.currentStepStatus = :failed and s.retryCount < :maxRetries
                    and s.updatedAt < :retryBefore and :allowRetry = true
                    and (s.errorMessage is null or s.errorMessage <> 'NON_NEWS_CONTENT'))
                or (s.currentStepStatus = :processing and s.updatedAt < :staleBefore))
            order by s.updatedAt asc, s.id asc
            """)
    List<Long> findRecoveryIds(
            @Param("step") PostSyncStep step,
            @Param("pending") PostSyncStatusType pending,
            @Param("failed") PostSyncStatusType failed,
            @Param("processing") PostSyncStatusType processing,
            @Param("maxRetries") int maxRetries,
            @Param("retryBefore") LocalDateTime retryBefore,
            @Param("staleBefore") LocalDateTime staleBefore,
            @Param("allowRetry") boolean allowRetry,
            Pageable pageable);


    long countByCurrentStepAndCurrentStepStatus(PostSyncStep currentStep, PostSyncStatusType currentStepStatus);

    long countByCurrentStepAndCurrentStepStatusAndUpdatedAtBefore(
            PostSyncStep currentStep,
            PostSyncStatusType currentStepStatus,
            LocalDateTime updatedAt
    );
}
