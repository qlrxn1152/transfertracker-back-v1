package com.dhoon.transfertracker.internal.member.kakao;

import com.dhoon.transfertracker.internal.member.auth.RefreshTokenCookieProvider;
import com.dhoon.transfertracker.internal.member.domain.Member;
import com.dhoon.transfertracker.internal.member.dto.response.MemberLoginResponseDto;
import com.dhoon.transfertracker.internal.member.service.MemberService;
import com.dhoon.transfertracker.internal.member.service.RefreshTokenService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

class KakaoOAuthControllerRefreshTest {
    private static final String FRONT = "https://veyro.example";
    private static final String WEB_CALLBACK = FRONT + "/api/auth/kakao/callback";
    private static final String LEGACY_CALLBACK = "https://api.veyro.example/api/auth/kakao/callback";
    private final KakaoOAuthClient kakao = mock(KakaoOAuthClient.class);
    private final MemberService members = mock(MemberService.class);
    private final RefreshTokenService refresh = mock(RefreshTokenService.class);
    private final KakaoOAuthController controller = new KakaoOAuthController(kakao, members, refresh,
            new RefreshTokenCookieProvider());

    @BeforeEach
    void configure() {
        ReflectionTestUtils.setField(controller, "frontendUrl", FRONT);
        ReflectionTestUtils.setField(controller, "redirectUri", LEGACY_CALLBACK);
        ReflectionTestUtils.setField(controller, "webRedirectUri", WEB_CALLBACK);
    }

    @Test
    void webCallbackUsesSameRedirectUriAndDoesNotExposeAccessTokenInUrl() {
        when(kakao.getKakaoId("code", WEB_CALLBACK)).thenReturn("123");
        when(members.loginWithKakao("123")).thenReturn(login());
        when(refresh.issue(1L, "previous")).thenReturn(
                new RefreshTokenService.IssuedToken("new-secret", Instant.now().plusSeconds(600)));
        var servlet = new MockHttpServletResponse();

        var result = controller.callback("code", "web.state", null, "web.state", "previous", servlet);

        assertThat(result.getHeaders().getLocation().toString()).isEqualTo(FRONT + "/auth/kakao/callback?session=1");
        assertThat(servlet.getHeaders(HttpHeaders.SET_COOKIE)).anyMatch(cookie -> cookie.contains("veyro_refresh=new-secret"));
        verify(kakao).getKakaoId("code", WEB_CALLBACK);
    }

    @Test
    void legacyCallbackRemainsCompatibleUntilNewWebOriginIsRegistered() {
        when(kakao.getKakaoId("code", LEGACY_CALLBACK)).thenReturn("123");
        when(members.loginWithKakao("123")).thenReturn(login());
        var result = controller.callback("code", "state", null, "state", null, new MockHttpServletResponse());
        assertThat(result.getHeaders().getLocation().toString()).contains("#accessToken=access");
        verifyNoInteractions(refresh);
    }

    @Test
    void stateMismatchNeverCreatesSession() {
        var result = controller.callback("code", "web.state", null, "wrong", null, new MockHttpServletResponse());
        assertThat(result.getHeaders().getLocation().toString()).contains("/login?kakaoError=");
        verifyNoInteractions(kakao, members, refresh);
    }

    @Test
    void webAuthorizationFallsBackToExistingOriginWhenUnconfigured() {
        ReflectionTestUtils.setField(controller, "webRedirectUri", "");
        var result = controller.authorize(true, new MockHttpServletResponse());
        assertThat(result.getHeaders().getLocation().toString()).isEqualTo("https://api.veyro.example/api/auth/kakao/authorize");
        verifyNoInteractions(kakao);
    }

    private MemberLoginResponseDto login() {
        Member member = Member.signUpWithKakao("123");
        ReflectionTestUtils.setField(member, "id", 1L);
        return MemberLoginResponseDto.of(member, "access");
    }
}
