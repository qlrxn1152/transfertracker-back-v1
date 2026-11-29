package com.dhoon.transfertracker.internal.member.controller;

import com.dhoon.transfertracker.internal.member.auth.AuthRequestGuard;
import com.dhoon.transfertracker.internal.member.auth.RefreshTokenCookieProvider;
import com.dhoon.transfertracker.internal.member.domain.Member;
import com.dhoon.transfertracker.internal.member.dto.request.MemberLoginRequestDto;
import com.dhoon.transfertracker.internal.member.dto.response.MemberLoginResponseDto;
import com.dhoon.transfertracker.internal.member.service.MemberService;
import com.dhoon.transfertracker.internal.member.service.RefreshTokenService;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

class MemberControllerRefreshTest {
    private static final String ORIGIN = "https://veyro.example";
    private final MemberService members = mock(MemberService.class);
    private final RefreshTokenService refresh = mock(RefreshTokenService.class);
    private final MemberController controller = new MemberController(members, refresh,
            new RefreshTokenCookieProvider(), new AuthRequestGuard(ORIGIN));

    @Test
    void browserLoginIssuesCookieAfterCredentialsAreVerified() {
        var credentials = new MemberLoginRequestDto("user", "password123!");
        when(members.login(credentials)).thenReturn(login());
        when(refresh.issue(1L, "previous")).thenReturn(
                new RefreshTokenService.IssuedToken("new-secret", Instant.now().plusSeconds(600)));

        var request = new MockHttpServletRequest();
        request.addHeader("Origin", ORIGIN);
        request.addHeader(AuthRequestGuard.HEADER, "1");

        var response = controller.login(credentials, "previous", request);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getHeaders().getFirst(HttpHeaders.SET_COOKIE)).contains("veyro_refresh=new-secret", "HttpOnly");
        var order = inOrder(members, refresh);
        order.verify(members).login(credentials);
        order.verify(refresh).issue(1L, "previous");
    }

    @Test
    void oldBearerOnlyClientRemainsCompatible() {
        var credentials = new MemberLoginRequestDto("user", "password123!");
        when(members.login(credentials)).thenReturn(login());

        var response = controller.login(credentials, null, new MockHttpServletRequest());
        assertThat(response.getBody().getAccessToken()).isEqualTo("access");
        assertThat(response.getHeaders().containsKey(HttpHeaders.SET_COOKIE)).isFalse();
        verifyNoInteractions(refresh);
    }

    @Test
    void forbiddenOriginCannotIssueCookieOrAuthenticate() {
        var request = new MockHttpServletRequest();
        request.addHeader("Origin", "https://attacker.example");
        request.addHeader(AuthRequestGuard.HEADER, "1");
        assertThat(controller.login(new MemberLoginRequestDto("user", "password123!"), null, request)
                .getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        verifyNoInteractions(members, refresh);
    }

    private MemberLoginResponseDto login() {
        Member member = Member.signUp("user", "encoded");
        ReflectionTestUtils.setField(member, "id", 1L);
        return MemberLoginResponseDto.of(member, "access");
    }
}
