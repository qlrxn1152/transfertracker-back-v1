package com.dhoon.transfertracker.internal.member.auth;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class RefreshTokenProviderTest {
    private final RefreshTokenProvider provider = new RefreshTokenProvider();

    @Test
    void tokensAreRandomAndParsedWithoutPersistingRawSecret() {
        String id = provider.newSessionId();
        String first = provider.createToken(id);
        String second = provider.createToken(id);
        assertThat(first).hasSize(80).isNotEqualTo(second);
        var parsed = provider.parse(first).orElseThrow();
        assertThat(parsed.sessionId()).isEqualTo(id);
        assertThat(parsed.hash()).hasSize(64).isNotEqualTo(first);
        assertThat(provider.matches(parsed.hash(), provider.hash(first))).isTrue();
        assertThat(provider.matches(parsed.hash(), provider.hash(second))).isFalse();
    }

    @Test
    void malformedTokensAreRejected() {
        assertThat(provider.parse(null)).isEmpty();
        assertThat(provider.parse("not-a-token")).isEmpty();
        assertThat(provider.parse(provider.newSessionId() + ".invalid")).isEmpty();
        assertThat(provider.parse("x".repeat(10000))).isEmpty();
    }
}
