package com.dhoon.transfertracker.internal.member.auth;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

class AccessTokenProviderTest {
    @Test
    void refreshedAccessTokenCannotOutliveSession() {
        JwtEncoder encoder = mock(JwtEncoder.class);
        when(encoder.encode(any(JwtEncoderParameters.class))).thenReturn(
                Jwt.withTokenValue("access").header("alg", "HS256").claim("sub", "1").build());
        AccessTokenProvider provider = new AccessTokenProvider(encoder);
        ReflectionTestUtils.setField(provider, "accessTokenExpirationSeconds", 3600L);
        Instant expiry = Instant.now().plusSeconds(60);

        assertThat(provider.createAccessToken(1L, expiry)).isEqualTo("access");
        ArgumentCaptor<JwtEncoderParameters> captor = ArgumentCaptor.forClass(JwtEncoderParameters.class);
        verify(encoder).encode(captor.capture());
        assertThat(captor.getValue().getClaims().getExpiresAt()).isEqualTo(expiry);
    }

    @Test
    void ordinaryAccessTokenStillLastsOneHour() {
        JwtEncoder encoder = mock(JwtEncoder.class);
        when(encoder.encode(any(JwtEncoderParameters.class))).thenReturn(
                Jwt.withTokenValue("access").header("alg", "HS256").claim("sub", "1").build());
        AccessTokenProvider provider = new AccessTokenProvider(encoder);
        ReflectionTestUtils.setField(provider, "accessTokenExpirationSeconds", 3600L);

        provider.createAccessToken(1L);
        ArgumentCaptor<JwtEncoderParameters> captor = ArgumentCaptor.forClass(JwtEncoderParameters.class);
        verify(encoder).encode(captor.capture());
        var claims = captor.getValue().getClaims();
        assertThat(java.time.Duration.between(claims.getIssuedAt(), claims.getExpiresAt()).getSeconds())
                .isEqualTo(3600);
    }
}
