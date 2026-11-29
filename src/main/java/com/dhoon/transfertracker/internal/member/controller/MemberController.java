package com.dhoon.transfertracker.internal.member.controller;

import com.dhoon.transfertracker.internal.member.auth.AuthRequestGuard;
import com.dhoon.transfertracker.internal.member.auth.RefreshTokenCookieProvider;
import com.dhoon.transfertracker.internal.member.service.RefreshTokenService;
import com.dhoon.transfertracker.internal.member.dto.request.MemberLoginRequestDto;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;

import static com.dhoon.transfertracker.internal.member.auth.RefreshTokenCookieProvider.COOKIE_NAME;
import com.dhoon.transfertracker.internal.member.dto.request.MemberSignUpRequestDto;
import com.dhoon.transfertracker.internal.member.dto.response.MemberLoginResponseDto;
import com.dhoon.transfertracker.internal.member.dto.response.MemberSignUpResponseDto;
import com.dhoon.transfertracker.internal.member.service.MemberService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

@RestController
@Slf4j
@RequiredArgsConstructor
public class MemberController {

    private final MemberService memberService;
    private final RefreshTokenService refreshTokenService;
    private final RefreshTokenCookieProvider cookies;
    private final AuthRequestGuard guard;

    @PostMapping("/api/members/signup")
    public ResponseEntity<MemberSignUpResponseDto> signUp(@Valid @RequestBody MemberSignUpRequestDto request) {
        MemberSignUpResponseDto response = memberService.singUp(request);

        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @PostMapping("/api/members/login")
    public ResponseEntity<MemberLoginResponseDto> login(
            @Valid @RequestBody MemberLoginRequestDto request,
            @CookieValue(name = COOKIE_NAME, required = false) String previousToken,
            HttpServletRequest httpRequest) {
        // Legacy bearer-only clients remain compatible during the web rollout.
        boolean cookieLogin = httpRequest.getHeader(AuthRequestGuard.HEADER) != null;
        if (cookieLogin && !guard.allows(httpRequest)) {
            return ResponseEntity.status(403).cacheControl(CacheControl.noStore()).build();
        }

        MemberLoginResponseDto response = memberService.login(request);
        var builder = ResponseEntity.ok().cacheControl(CacheControl.noStore());
        if (cookieLogin) {
            var issued = refreshTokenService.issue(response.getMemberId(), previousToken);
            builder.header(HttpHeaders.SET_COOKIE, cookies.issue(issued.token(), issued.expiresAt()).toString());
        }
        return builder.body(response);
    }

    @GetMapping("/api/members/me")
    public ResponseEntity<Long> getMyMemberId(@AuthenticationPrincipal Jwt jwt) {
        Long memberId = Long.valueOf(jwt.getSubject());

        return ResponseEntity.ok(memberId);
    }


}
