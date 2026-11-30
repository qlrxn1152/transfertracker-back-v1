package com.dhoon.transfertracker.internal.notification.repository;

import com.dhoon.transfertracker.internal.notification.domain.MemberNotification;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import java.time.LocalDateTime;
import java.util.List;

public interface MemberNotificationRepository extends JpaRepository<MemberNotification, Long> {
    @Modifying
    @Query(value = """
        INSERT INTO member_notification
          (member_id, post_id, notification_type, title, message, created_at, reason_details)
        VALUES (:memberId, :postId, :type, :title, :message, :createdAt, :reasons)
        ON DUPLICATE KEY UPDATE notification_id = notification_id
        """, nativeQuery = true)
    void insertOnce(@Param("memberId") Long memberId, @Param("postId") Long postId,
                    @Param("type") String type, @Param("title") String title,
                    @Param("message") String message, @Param("createdAt") LocalDateTime createdAt, @Param("reasons") String reasons);

    @Query("""
        select n from MemberNotification n
        where n.memberId = :memberId and n.deletedAt is null and n.id < :before
        order by n.id desc
        """)
    List<MemberNotification> findInbox(@Param("memberId") Long memberId, @Param("before") Long before, Pageable pageable);

    @Query("""
        select n from MemberNotification n
        where n.memberId = :memberId and n.deletedAt is null and n.id < :before and n.readAt is null
        order by n.id desc
        """)
    List<MemberNotification> findUnread(@Param("memberId") Long memberId, @Param("before") Long before, Pageable pageable);

    long countByMemberIdAndReadAtIsNullAndDeletedAtIsNull(Long memberId);

    @Modifying
    @Query("update MemberNotification n set n.readAt = :now where n.memberId = :memberId and n.deletedAt is null and n.id = :id and n.readAt is null")
    int markRead(@Param("memberId") Long memberId, @Param("id") Long id, @Param("now") LocalDateTime now);

    boolean existsByIdAndMemberIdAndDeletedAtIsNull(Long id, Long memberId);

    @Modifying
    @Query("update MemberNotification n set n.readAt = :now where n.memberId = :memberId and n.deletedAt is null and n.readAt is null")
    int markAllRead(@Param("memberId") Long memberId, @Param("now") LocalDateTime now);
    boolean existsByIdAndMemberId(Long id, Long memberId);

    @Modifying
    @Query("update MemberNotification n set n.deletedAt = :now where n.memberId = :memberId and n.id = :id and n.deletedAt is null")
    int deleteOne(@Param("memberId") Long memberId, @Param("id") Long id, @Param("now") LocalDateTime now);

    @Modifying
    @Query("update MemberNotification n set n.deletedAt = :now where n.memberId = :memberId and n.deletedAt is null")
    int deleteAllVisible(@Param("memberId") Long memberId, @Param("now") LocalDateTime now);
}
