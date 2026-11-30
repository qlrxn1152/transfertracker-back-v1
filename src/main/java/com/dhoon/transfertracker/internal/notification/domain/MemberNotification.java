package com.dhoon.transfertracker.internal.notification.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import java.time.LocalDateTime;

@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Table(name = "member_notification")
public class MemberNotification {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "notification_id")
    private Long id;
    @Column(name = "member_id", nullable = false)
    private Long memberId;
    @Column(name = "post_id", nullable = false)
    private Long postId;
    @Column(name = "notification_type", nullable = false, length = 20)
    private String notificationType;
    @Column(nullable = false)
    private String title;
    @Column(nullable = false, length = 500)
    private String message;
    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;
    @Column(name = "reason_details", columnDefinition = "TEXT")
    private String reasonDetails;
    @Column(name = "deleted_at")
    private LocalDateTime deletedAt;
    @Column(name = "read_at")
    private LocalDateTime readAt;
}
