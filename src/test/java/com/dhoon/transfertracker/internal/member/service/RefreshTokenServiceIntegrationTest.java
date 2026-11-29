package com.dhoon.transfertracker.internal.member.service;

import com.dhoon.transfertracker.TransferTrackerApplication;
import com.dhoon.transfertracker.internal.member.auth.AccessTokenProvider;
import com.dhoon.transfertracker.internal.member.auth.RefreshTokenProvider;
import com.dhoon.transfertracker.internal.member.domain.Member;
import com.dhoon.transfertracker.internal.member.repository.MemberRepository;
import com.dhoon.transfertracker.internal.member.repository.RefreshSessionRepository;
import com.dhoon.transfertracker.internal.member.repository.UsedRefreshTokenRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.mysql.MySQLContainer;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;

@DataJpaTest
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@Testcontainers
@ActiveProfiles("test")
@ContextConfiguration(classes = TransferTrackerApplication.class)
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import({RefreshTokenService.class, RefreshTokenProvider.class})
class RefreshTokenServiceIntegrationTest {
    @Container
    static MySQLContainer mysql = new MySQLContainer("mysql:8.4");

    @DynamicPropertySource
    static void configure(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", mysql::getJdbcUrl);
        registry.add("spring.datasource.username", mysql::getUsername);
        registry.add("spring.datasource.password", mysql::getPassword);
    }

    @Autowired private RefreshTokenService service;
    @Autowired private RefreshTokenProvider tokens;
    @Autowired private RefreshSessionRepository sessions;
    @Autowired private UsedRefreshTokenRepository usedTokens;
    @Autowired private MemberRepository members;
    @Autowired private javax.sql.DataSource dataSource;
    @MockitoBean private AccessTokenProvider accessTokenProvider;
    private Long memberId;

    @BeforeEach
    void setUp() {
        memberId = members.saveAndFlush(Member.signUp("refresh-" + UUID.randomUUID(), "encoded")).getId();
        when(accessTokenProvider.createAccessToken(anyLong(), any(Instant.class))).thenReturn("access");
    }

    @Test
    void rotatesAndKeepsAbsoluteExpiryAndHashOnly() {
        var issued = service.issue(memberId, null);
        var parsed = tokens.parse(issued.token()).orElseThrow();
        var saved = sessions.findById(parsed.sessionId()).orElseThrow();
        assertThat(saved.getCurrentTokenHash()).isEqualTo(parsed.hash()).isNotEqualTo(issued.token());
        assertThat(Duration.between(saved.getCreatedAt(), saved.getExpiresAt())).isEqualTo(Duration.ofDays(7));

        var result = service.refresh(issued.token()).orElseThrow();
        assertThat(result.response().getMemberId()).isEqualTo(memberId);
        assertThat(result.response().getAccessToken()).isEqualTo("access");
        assertThat(result.refreshToken().token()).isNotEqualTo(issued.token());
        assertThat(result.refreshToken().expiresAt()).isEqualTo(issued.expiresAt());
        assertThat(usedTokens.existsByTokenHashAndSessionId(parsed.hash(), parsed.sessionId())).isTrue();
        assertThat(sessions.findById(parsed.sessionId()).orElseThrow().getCurrentTokenHash())
                .isEqualTo(tokens.hash(result.refreshToken().token()));
    }

    @Test
    void replayRevokesFamilyButDoesNotAffectOtherDevice() {
        var first = service.issue(memberId, null);
        var secondDevice = service.issue(memberId, null);
        var next = service.refresh(first.token()).orElseThrow().refreshToken();

        assertThat(service.refresh(first.token())).isEmpty();
        assertThat(service.refresh(next.token())).isEmpty();
        assertThat(sessions.findById(tokens.parse(first.token()).orElseThrow().sessionId())
                .orElseThrow().getRevokedAt()).isNotNull();
        assertThat(service.refresh(secondDevice.token())).isPresent();
    }

    @Test
    void guessedSecretCannotRevokeLegitimateSession() {
        var issued = service.issue(memberId, null);
        String id = tokens.parse(issued.token()).orElseThrow().sessionId();
        assertThat(service.refresh(tokens.createToken(id))).isEmpty();
        assertThat(sessions.findById(id).orElseThrow().getRevokedAt()).isNull();
        assertThat(service.refresh(issued.token())).isPresent();
    }

    @Test
    void logoutRevokesSessionAndIsIdempotent() {
        var issued = service.issue(memberId, null);
        var next = service.refresh(issued.token()).orElseThrow().refreshToken();
        service.logout(issued.token()); // stale but authentic credential belongs to the same family
        service.logout(next.token());
        assertThat(service.refresh(next.token())).isEmpty();
    }

    @Test
    void loginReplacesOnlyPreviousBrowserSession() {
        var old = service.issue(memberId, null);
        var other = service.issue(memberId, null);
        var replacement = service.issue(memberId, old.token());

        assertThat(service.refresh(old.token())).isEmpty();
        assertThat(service.refresh(other.token())).isPresent();
        assertThat(service.refresh(replacement.token())).isPresent();
    }

    @Test
    void expiredSessionCannotRefreshAndHistoryIsCleanedAfterRetention() {
        var issued = service.issue(memberId, null);
        var rotated = service.refresh(issued.token()).orElseThrow().refreshToken();
        var parsed = tokens.parse(issued.token()).orElseThrow();
        new JdbcTemplate(dataSource).update("update refresh_session set expires_at=? where session_id=?",
                java.sql.Timestamp.valueOf(LocalDateTime.now(ZoneOffset.UTC).minusDays(8)), parsed.sessionId());

        assertThat(service.refresh(rotated.token())).isEmpty();
        service.cleanExpiredSessions();
        assertThat(sessions.findById(parsed.sessionId())).isEmpty();
        assertThat(usedTokens.findById(parsed.hash())).isEmpty();
    }

    @Test
    void concurrentReplayCannotRotateSameCredentialTwice() throws Exception {
        var issued = service.issue(memberId, null);
        CountDownLatch start = new CountDownLatch(1);
        try (var workers = Executors.newFixedThreadPool(2)) {
            var first = workers.submit(() -> { start.await(); return service.refresh(issued.token()); });
            var second = workers.submit(() -> { start.await(); return service.refresh(issued.token()); });
            start.countDown();
            var a = first.get(15, TimeUnit.SECONDS);
            var b = second.get(15, TimeUnit.SECONDS);
            assertThat((a.isPresent() ? 1 : 0) + (b.isPresent() ? 1 : 0)).isEqualTo(1);
            var rotated = a.orElseGet(b::orElseThrow).refreshToken();
            assertThat(service.refresh(rotated.token())).isEmpty();
        }
    }
}
