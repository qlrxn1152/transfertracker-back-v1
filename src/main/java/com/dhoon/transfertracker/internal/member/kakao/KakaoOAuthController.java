package com.dhoon.transfertracker.internal.member.kakao;

import com.dhoon.transfertracker.internal.member.auth.RefreshTokenCookieProvider;
import com.dhoon.transfertracker.internal.member.service.RefreshTokenService;
import com.dhoon.transfertracker.internal.member.dto.response.MemberLoginResponseDto;
import org.springframework.http.CacheControl;

import static com.dhoon.transfertracker.internal.member.auth.RefreshTokenCookieProvider.COOKIE_NAME;
import com.dhoon.transfertracker.internal.member.service.MemberService;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.UUID;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/auth/kakao")
public class KakaoOAuthController {

    private static final String STATE_COOKIE = "transfertracker_kakao_state";

    private final KakaoOAuthClient kakaoOAuthClient;
    private final MemberService memberService;
    private final RefreshTokenService refreshTokenService;
    private final RefreshTokenCookieProvider cookies;

    @Value("${app.oauth.frontend-url:http://localhost:5173}")
    private String frontendUrl;

    @Value("${app.oauth.kakao.redirect-uri:}")
    private String redirectUri;

    @Value("${app.oauth.kakao.web-redirect-uri:}")
    private String webRedirectUri;

    @GetMapping("/authorize")
    public ResponseEntity<Void> authorize(
            @RequestParam(defaultValue = "false") boolean web,
            HttpServletResponse response) {
        String callback = web ? webCallbackUri() : redirectUri;
        if (web && callback == null) {
            // No new callback registered yet. Start the entire legacy flow on its own origin
            // so its state cookie still reaches the old callback. Never mix the two origins.
            return ResponseEntity.status(302).cacheControl(CacheControl.noStore())
                    .location(URI.create(redirectUri).resolve("/api/auth/kakao/authorize"))
                    .build();
        }
        String state = (web ? "web." : "") + UUID.randomUUID();
        ResponseCookie cookie = ResponseCookie.from(STATE_COOKIE, state)
                .httpOnly(true)
                .secure(frontendUrl.startsWith("https://"))
                .sameSite("Lax")
                .path("/api/auth/kakao")
                .maxAge(300)
                .build();

        response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());

        return ResponseEntity.status(302)
                .cacheControl(CacheControl.noStore())
                .location(URI.create(kakaoOAuthClient.authorizationUrl(state, callback)))
                .build();
    }

    @GetMapping("/callback")
    public ResponseEntity<Void> callback(
            @RequestParam(required = false) String code,
            @RequestParam(required = false) String state,
            @RequestParam(required = false) String error,
            @CookieValue(value = STATE_COOKIE, required = false) String expectedState,
            @CookieValue(value = COOKIE_NAME, required = false) String previousToken,
            HttpServletResponse response
    ) {
        clearStateCookie(response);

        if (error != null || code == null || !sameState(expectedState, state)) {
            return redirectToLoginError("카카오 로그인이 취소되었거나 만료되었습니다.");
        }

        try {
            boolean web = state.startsWith("web.");
            String callback = web ? webCallbackUri() : redirectUri;
            if (callback == null) return redirectToLoginError("카카오 로그인 설정이 변경되었습니다. 다시 시도해 주세요.");
            String kakaoId = kakaoOAuthClient.getKakaoId(code, callback);
            MemberLoginResponseDto login = memberService.loginWithKakao(kakaoId);
            if (web) {
                var issued = refreshTokenService.issue(login.getMemberId(), previousToken);
                response.addHeader(HttpHeaders.SET_COOKIE,
                        cookies.issue(issued.token(), issued.expiresAt()).toString());
                return ResponseEntity.status(302)
                        .cacheControl(CacheControl.noStore())
                        .location(URI.create(frontendUrl + "/auth/kakao/callback?session=1"))
                        .build();
            }
            // Transitional compatibility until the Kakao redirect URI is moved to the web origin.
            String fragment = "accessToken=" + encode(login.getAccessToken())
                    + "&memberId=" + login.getMemberId()
                    + "&loginId=" + encode(login.getLoginId())
                    + "&memberGrade=" + encode(login.getMemberGrade().name());

            return ResponseEntity.status(302)
                    .cacheControl(CacheControl.noStore())
                    .location(URI.create(frontendUrl + "/auth/kakao/callback#" + fragment))
                    .build();
        } catch (Exception exception) {
            return redirectToLoginError("카카오 로그인을 완료하지 못했습니다.");
        }
    }

    private String webCallbackUri() {
        String configured = webRedirectUri.isBlank() ? redirectUri : webRedirectUri;
        URI frontend = URI.create(frontendUrl);
        URI callback = URI.create(configured);
        boolean sameOrigin = frontend.getHost() != null && frontend.getHost().equalsIgnoreCase(callback.getHost())
                && frontend.getScheme().equalsIgnoreCase(callback.getScheme())
                && frontend.getPort() == callback.getPort()
                && "/api/auth/kakao/callback".equals(callback.getPath())
                && callback.getRawQuery() == null && callback.getFragment() == null;
        if (!sameOrigin && !webRedirectUri.isBlank()) {
            throw new IllegalStateException("KAKAO_WEB_REDIRECT_URI must be the frontend callback URL");
        }
        return sameOrigin ? configured : null;
    }

    private ResponseEntity<Void> redirectToLoginError(String message) {
        return ResponseEntity.status(302)
                .cacheControl(CacheControl.noStore())
                .location(URI.create(frontendUrl + "/login?kakaoError=" + encode(message)))
                .build();
    }

    private boolean sameState(String expected, String actual) {
        if (expected == null || actual == null) return false;
        return MessageDigest.isEqual(
                expected.getBytes(StandardCharsets.UTF_8),
                actual.getBytes(StandardCharsets.UTF_8)
        );
    }

    private void clearStateCookie(HttpServletResponse response) {
        ResponseCookie cookie = ResponseCookie.from(STATE_COOKIE, "")
                .httpOnly(true)
                .secure(frontendUrl.startsWith("https://"))
                .sameSite("Lax")
                .path("/api/auth/kakao")
                .maxAge(0)
                .build();
        response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
    }

    private String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }
}
