package com.dhoon.transfertracker.internal.member.domain;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Table(name = "used_refresh_token")
public class UsedRefreshToken {
    @Id
    @Column(name = "token_hash", length = 64)
    private String tokenHash;

    @Column(name = "session_id", nullable = false, length = 36)
    private String sessionId;

    public static UsedRefreshToken of(String tokenHash, String sessionId) {
        UsedRefreshToken token = new UsedRefreshToken();
        token.tokenHash = tokenHash;
        token.sessionId = sessionId;
        return token;
    }
}
