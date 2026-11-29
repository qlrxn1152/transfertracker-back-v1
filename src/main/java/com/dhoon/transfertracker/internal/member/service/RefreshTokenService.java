package com.dhoon.transfertracker.internal.member.service;

import com.dhoon.transfertracker.internal.member.auth.AccessTokenProvider;
import com.dhoon.transfertracker.internal.member.auth.RefreshTokenProvider;
import com.dhoon.transfertracker.internal.member.domain.Member;
import com.dhoon.transfertracker.internal.member.domain.RefreshSession;
import com.dhoon.transfertracker.internal.member.domain.UsedRefreshToken;
import com.dhoon.transfertracker.internal.member.dto.response.MemberLoginResponseDto;
import com.dhoon.transfertracker.internal.member.repository.MemberRepository;
import com.dhoon.transfertracker.internal.member.repository.RefreshSessionRepository;
import com.dhoon.transfertracker.internal.member.repository.UsedRefreshTokenRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.Optional;

@Service
@Slf4j
@RequiredArgsConstructor
public class RefreshTokenService {
    private final MemberRepository memberRepository;
    private final RefreshSessionRepository sessionRepository;
    private final UsedRefreshTokenRepository usedTokenRepository;
    private final RefreshTokenProvider tokenProvider;
    private final AccessTokenProvider accessTokenProvider;

    /** One independently revocable session per login. Raw tokens never enter the DB. */
    @Transactional
    public IssuedToken issue(Long memberId, String previousToken) {
        LocalDateTime now = now();
        revokeMatching(previousToken, now);
        Member member = memberRepository.findById(memberId).orElseThrow();
        String sessionId = tokenProvider.newSessionId();
        String raw = tokenProvider.createToken(sessionId);
        LocalDateTime expiry = now.plusDays(7);
        sessionRepository.save(RefreshSession.create(sessionId, member, tokenProvider.hash(raw), now, expiry));
        return new IssuedToken(raw, expiry.toInstant(ZoneOffset.UTC));
    }

    /** Lock the family, not the individual token. Returning empty commits replay revocation. */
    @Transactional
    public Optional<RefreshResult> refresh(String raw) {
        var parsed = tokenProvider.parse(raw);
        if (parsed.isEmpty()) return Optional.empty();
        var token = parsed.get();
        var found = sessionRepository.findLockedById(token.sessionId());
        if (found.isEmpty()) return Optional.empty();

        RefreshSession session = found.get();
        LocalDateTime now = now();
        if (!session.isActive(now)) return Optional.empty();

        if (!tokenProvider.matches(session.getCurrentTokenHash(), token.hash())) {
            if (usedTokenRepository.existsByTokenHashAndSessionId(token.hash(), session.getId())) {
                session.revoke(now);
                log.warn("Refresh token reuse detected. memberId={}", session.getMember().getId());
            }
            // An arbitrary secret with a guessed session ID must not revoke a session.
            return Optional.empty();
        }

        usedTokenRepository.save(UsedRefreshToken.of(token.hash(), session.getId()));
        String next = tokenProvider.createToken(session.getId());
        session.rotate(tokenProvider.hash(next), now);
        Instant expiry = session.getExpiresAt().toInstant(ZoneOffset.UTC);
        Member member = session.getMember();
        String access = accessTokenProvider.createAccessToken(member.getId(), expiry);
        return Optional.of(new RefreshResult(MemberLoginResponseDto.of(member, access),
                new IssuedToken(next, expiry)));
    }

    @Transactional
    public void logout(String raw) {
        revokeMatching(raw, now());
    }

    private void revokeMatching(String raw, LocalDateTime now) {
        tokenProvider.parse(raw).ifPresent(token ->
                sessionRepository.findLockedById(token.sessionId()).ifPresent(session -> {
                    if (tokenProvider.matches(session.getCurrentTokenHash(), token.hash())
                            || usedTokenRepository.existsByTokenHashAndSessionId(token.hash(), session.getId())) {
                        session.revoke(now);
                    }
                }));
    }

    // Keep replay history until after the absolute expiry, then cascade-delete it.
    @Scheduled(initialDelayString = "PT1H", fixedDelayString = "PT24H")
    @Transactional
    public void cleanExpiredSessions() {
        int count = sessionRepository.deleteExpiredBefore(now().minusDays(7));
        if (count > 0) log.info("Expired refresh sessions removed: {}", count);
    }

    private static LocalDateTime now() {
        return LocalDateTime.ofInstant(Instant.now().truncatedTo(ChronoUnit.SECONDS), ZoneOffset.UTC);
    }

    // Never log these records: they contain the raw credential.
    public record IssuedToken(String token, Instant expiresAt) {
        @Override public String toString() { return "IssuedToken[redacted, expiresAt=" + expiresAt + "]"; }
    }
    public record RefreshResult(MemberLoginResponseDto response, IssuedToken refreshToken) {}
}
