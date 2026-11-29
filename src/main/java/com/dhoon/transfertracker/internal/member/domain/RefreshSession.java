package com.dhoon.transfertracker.internal.member.domain;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Table(name = "refresh_session")
public class RefreshSession {
    @Id
    @Column(name = "session_id", length = 36)
    private String id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "member_id", nullable = false)
    private Member member;

    @Column(name = "current_token_hash", nullable = false, unique = true, length = 64)
    private String currentTokenHash;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "expires_at", nullable = false)
    private LocalDateTime expiresAt;

    @Column(name = "revoked_at")
    private LocalDateTime revokedAt;

    public static RefreshSession create(String id, Member member, String tokenHash,
                                        LocalDateTime now, LocalDateTime expiresAt) {
        if (!expiresAt.isAfter(now)) throw new IllegalArgumentException("Invalid session expiry");
        RefreshSession session = new RefreshSession();
        session.id = id;
        session.member = member;
        session.currentTokenHash = tokenHash;
        session.createdAt = now;
        session.expiresAt = expiresAt;
        return session;
    }

    public boolean isActive(LocalDateTime now) {
        return revokedAt == null && expiresAt.isAfter(now);
    }

    public void rotate(String nextHash, LocalDateTime now) {
        if (!isActive(now)) throw new IllegalStateException("Inactive refresh session");
        currentTokenHash = nextHash;
    }

    public void revoke(LocalDateTime now) {
        if (revokedAt == null) revokedAt = now;
    }
}
