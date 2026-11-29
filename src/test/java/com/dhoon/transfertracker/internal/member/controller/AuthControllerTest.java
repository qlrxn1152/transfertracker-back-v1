package com.dhoon.transfertracker.internal.member.controller;

import com.dhoon.transfertracker.internal.member.auth.AuthRequestGuard;
import com.dhoon.transfertracker.internal.member.auth.RefreshTokenCookieProvider;
import com.dhoon.transfertracker.internal.member.domain.Member;
import com.dhoon.transfertracker.internal.member.dto.response.MemberLoginResponseDto;
import com.dhoon.transfertracker.internal.member.service.RefreshTokenService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Instant;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

class AuthControllerTest {
    private static final String ORIGIN = "https://veyro.example";
    private final RefreshTokenService service = mock(RefreshTokenService.class);
    private final RefreshTokenCookieProvider cookies = new RefreshTokenCookieProvider();
    private final AuthController controller = new AuthController(service, cookies, new AuthRequestGuard(ORIGIN));

    @BeforeEach
    void secureCookies() {
        ReflectionTestUtils.setField(cookies, "secure", true);
    }

    @Test
    void refreshReturnsOnlyAccessTokenInBodyAndRotatedHttpOnlyCookie() {
        Member member = Member.signUp("test", "encoded");
        ReflectionTestUtils.setField(member, "id", 1L);
        var issued = new RefreshTokenService.IssuedToken("next-secret", Instant.now().plusSeconds(600));
        when(service.refresh("old-secret")).thenReturn(Optional.of(new RefreshTokenService.RefreshResult(
                MemberLoginResponseDto.of(member, "access"), issued)));

        var response = controller.refresh("old-secret", request(ORIGIN, "1"));
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody().getAccessToken()).isEqualTo("access");
        assertThat(response.getHeaders().getFirst(HttpHeaders.SET_COOKIE))
                .contains("veyro_refresh=next-secret", "HttpOnly", "Secure", "SameSite=Lax", "Path=/api");
        assertThat(response.getHeaders().getCacheControl()).contains("no-store");
    }

    @Test
    void invalidSessionClearsCookieAndReturnsUnauthorized() {
        when(service.refresh("invalid")).thenReturn(Optional.empty());
        var response = controller.refresh("invalid", request(ORIGIN, "1"));
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(response.getHeaders().getFirst(HttpHeaders.SET_COOKIE)).contains("Max-Age=0");
    }

    @Test
    void wrongOriginOrMissingHeaderCannotUseCookie() {
        assertThat(controller.refresh("token", request("https://attacker.example", "1")).getStatusCode())
                .isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(controller.refresh("token", request(ORIGIN, null)).getStatusCode())
                .isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(controller.logout("token", request(null, "1")).getStatusCode())
                .isEqualTo(HttpStatus.FORBIDDEN);
        verifyNoInteractions(service);
    }

    @Test
    void logoutRevokesAndClearsCookie() {
        var response = controller.logout("token", request(ORIGIN, "1"));
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
        assertThat(response.getHeaders().getFirst(HttpHeaders.SET_COOKIE)).contains("Max-Age=0");
        verify(service).logout("token");
    }

    private MockHttpServletRequest request(String origin, String header) {
        var request = new MockHttpServletRequest("POST", "/api/auth/refresh");
        if (origin != null) request.addHeader("Origin", origin);
        if (header != null) request.addHeader(AuthRequestGuard.HEADER, header);
        return request;
    }
}
