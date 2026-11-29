package com.dhoon.transfertracker.internal.member.auth;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Component;

import java.time.Instant;


@Component
@RequiredArgsConstructor
public class AccessTokenProvider {

    private final JwtEncoder jwtEncoder;

    @Value("${jwt.access-token-expiration-seconds}")
    private long accessTokenExpirationSeconds;


    public String createAccessToken(Long memberId) {
        return createAccessToken(memberId, Instant.MAX);
    }

    /** Refreshed access tokens must not outlive the absolute login session. */
    public String createAccessToken(Long memberId, Instant expiresNoLaterThan) {
        Instant now = Instant.now();
        Instant expiresAt = now.plusSeconds(accessTokenExpirationSeconds);
        if (expiresNoLaterThan.isBefore(expiresAt)) expiresAt = expiresNoLaterThan;
        if (!expiresAt.isAfter(now)) throw new IllegalArgumentException("Session expired");

        JwtClaimsSet claims =
                JwtClaimsSet.builder()
                        .subject(memberId.toString())
                        .issuedAt(now)
                        .expiresAt(expiresAt)
                        .build();


        return jwtEncoder
                .encode(JwtEncoderParameters.from(claims))
                .getTokenValue();
    }
}