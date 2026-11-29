package com.dhoon.transfertracker.internal.member.controller;

import com.dhoon.transfertracker.internal.member.auth.AuthRequestGuard;
import com.dhoon.transfertracker.internal.member.auth.RefreshTokenCookieProvider;
import com.dhoon.transfertracker.internal.member.dto.response.MemberLoginResponseDto;
import com.dhoon.transfertracker.internal.member.service.RefreshTokenService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import static com.dhoon.transfertracker.internal.member.auth.RefreshTokenCookieProvider.COOKIE_NAME;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/auth")
public class AuthController {
    private final RefreshTokenService refreshTokenService;
    private final RefreshTokenCookieProvider cookies;
    private final AuthRequestGuard guard;

    @PostMapping("/refresh")
    public ResponseEntity<MemberLoginResponseDto> refresh(
            @CookieValue(name = COOKIE_NAME, required = false) String token,
            HttpServletRequest request) {
        if (!guard.allows(request)) return ResponseEntity.status(403).cacheControl(CacheControl.noStore()).build();
        return refreshTokenService.refresh(token)
                .map(result -> ResponseEntity.ok().cacheControl(CacheControl.noStore())
                        .header(HttpHeaders.SET_COOKIE,
                                cookies.issue(result.refreshToken().token(), result.refreshToken().expiresAt()).toString())
                        .body(result.response()))
                .orElseGet(() -> ResponseEntity.status(401).cacheControl(CacheControl.noStore())
                        .header(HttpHeaders.SET_COOKIE, cookies.clear().toString()).build());
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(
            @CookieValue(name = COOKIE_NAME, required = false) String token,
            HttpServletRequest request) {
        if (!guard.allows(request)) return ResponseEntity.status(403).cacheControl(CacheControl.noStore()).build();
        refreshTokenService.logout(token);
        return ResponseEntity.noContent().cacheControl(CacheControl.noStore())
                .header(HttpHeaders.SET_COOKIE, cookies.clear().toString()).build();
    }
}
