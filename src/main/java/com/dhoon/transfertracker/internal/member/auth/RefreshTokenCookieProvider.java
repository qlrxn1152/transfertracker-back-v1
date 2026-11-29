package com.dhoon.transfertracker.internal.member.auth;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;

@Component
public class RefreshTokenCookieProvider {
    public static final String COOKIE_NAME = "veyro_refresh";

    @Value("${app.auth.refresh-cookie-secure:false}")
    private boolean secure;

    public ResponseCookie issue(String token, Instant expiresAt) {
        long remainingSeconds = Math.max(0, Duration.between(Instant.now(), expiresAt).getSeconds());
        return cookie(token, remainingSeconds);
    }

    public ResponseCookie clear() {
        return cookie("", 0);
    }

    private ResponseCookie cookie(String token, long maxAge) {
        return ResponseCookie.from(COOKIE_NAME, token)
                .httpOnly(true)
                .secure(secure)
                .sameSite("Lax")
                .path("/api")
                .maxAge(maxAge)
                .build();
    }
}
