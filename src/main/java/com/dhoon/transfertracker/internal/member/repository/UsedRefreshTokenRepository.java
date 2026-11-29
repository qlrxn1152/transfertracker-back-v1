package com.dhoon.transfertracker.internal.member.repository;

import com.dhoon.transfertracker.internal.member.domain.UsedRefreshToken;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UsedRefreshTokenRepository extends JpaRepository<UsedRefreshToken, String> {
    boolean existsByTokenHashAndSessionId(String tokenHash, String sessionId);
}
