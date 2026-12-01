package com.dhoon.transfertracker.internal.post.sync.service;

import com.dhoon.transfertracker.TransferTrackerApplication;
import com.dhoon.transfertracker.external.openai.dto.response.TranslationResult;
import com.dhoon.transfertracker.internal.player.domain.Player;
import com.dhoon.transfertracker.internal.player.repository.PlayerRepository;
import com.dhoon.transfertracker.internal.post.domain.PostJournalist;
import com.dhoon.transfertracker.internal.post.domain.PostSyncStatusType;
import com.dhoon.transfertracker.internal.post.domain.PostSyncStep;
import com.dhoon.transfertracker.internal.post.record.PostGenerationResult;
import com.dhoon.transfertracker.internal.post.record.TeamAssignPostResult;
import com.dhoon.transfertracker.internal.post.repository.PostPlayerRepository;
import com.dhoon.transfertracker.internal.post.repository.PostRepository;
import com.dhoon.transfertracker.internal.post.repository.PostSyncStatusRepository;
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
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.mysql.MySQLContainer;

import javax.sql.DataSource;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static com.dhoon.transfertracker.internal.post.domain.PostSyncStep.*;
import static com.dhoon.transfertracker.internal.post.sync.service.PostSaveTxService.ClaimMode;
import static org.assertj.core.api.Assertions.*;

@DataJpaTest
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@Testcontainers
@ActiveProfiles("test")
@ContextConfiguration(classes = TransferTrackerApplication.class)
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import(PostSaveTxService.class)
class PostSaveTxServiceRecoveryIntegrationTest {

    @Container
    static MySQLContainer mysql = new MySQLContainer("mysql:8.4");

    @DynamicPropertySource
    static void configureProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", mysql::getJdbcUrl);
        registry.add("spring.datasource.username", mysql::getUsername);
        registry.add("spring.datasource.password", mysql::getPassword);
    }

    @Autowired private PostSaveTxService txService;
    @Autowired private PostSyncStatusRepository statusRepository;
    @Autowired private PostRepository postRepository;
    @Autowired private PostPlayerRepository postPlayerRepository;
    @Autowired private PlayerRepository playerRepository;
    @Autowired private DataSource dataSource;

    @Test
    void concurrentWorkersCanClaimTheSamePostOnlyOnce() throws Exception {
        Long id = save("Football news");
        CountDownLatch start = new CountDownLatch(1);
        try (var workers = Executors.newFixedThreadPool(2)) {
            var first = workers.submit(() -> {
                start.await();
                return claim(id, ASSIGN, ClaimMode.NEW);
            });
            var second = workers.submit(() -> {
                start.await();
                return claim(id, ASSIGN, ClaimMode.NEW);
            });
            start.countDown();

            int claimed = (first.get(10, TimeUnit.SECONDS).isPresent() ? 1 : 0)
                    + (second.get(10, TimeUnit.SECONDS).isPresent() ? 1 : 0);
            assertThat(claimed).isEqualTo(1);
        }
        assertThat(statusRepository.findByPostId(id).orElseThrow().getCurrentStepStatus())
                .isEqualTo(PostSyncStatusType.PROCESSING);
    }

    @Test
    void staleWorkerCannotCommitAfterRecoveryClaim() {
        Long id = save("Football news");
        var first = claim(id, ASSIGN, ClaimMode.NEW).orElseThrow();
        age(id);

        assertThat(txService.getRecoveryIds(ASSIGN, LocalDateTime.now().minusMinutes(5),
                LocalDateTime.now().minusMinutes(30), 3, 100)).contains(id);

        var recovered = claim(id, ASSIGN, ClaimMode.RECOVERY).orElseThrow();
        assertThat(recovered.attempt()).isEqualTo(first.attempt() + 1);
        var assignment = new TeamAssignPostResult(id, List.of(), List.of());
        assertThatThrownBy(() -> txService.completeAssignment(first, assignment))
                .isInstanceOf(IllegalStateException.class);
        assertThat(txService.failClaim(first, "old failure")).isFalse();

        txService.completeAssignment(recovered, assignment);
        var translation = claim(id, TRANSLATE, ClaimMode.RECOVERY).orElseThrow();
        txService.completeTranslation(translation, TranslationResult.of(id, "축구 소식"));
        var notification = claim(id, NOTIFICATION, ClaimMode.NEW).orElseThrow();
        txService.completeNotification(notification);

        assertThat(statusRepository.findByPostId(id).orElseThrow().getCurrentStepStatus())
                .isEqualTo(PostSyncStatusType.COMPLETED);
        assertThat(postRepository.findById(id).orElseThrow().getContent()).isEqualTo("축구 소식");
        assertThat(claim(id, NOTIFICATION, ClaimMode.RECOVERY)).isEmpty();
    }

    @Test
    void ambiguousPlayerNamesDoNotBreakAssignmentOrLinkWrongPlayers() {
        String name = "Same Name " + UUID.randomUUID();
        playerRepository.saveAndFlush(Player.createPlayer(name, 980001L));
        playerRepository.saveAndFlush(Player.createPlayer(name, 980002L));

        Long id = save("Football news about a player");
        var assigned = claim(id, ASSIGN, ClaimMode.NEW).orElseThrow();
        txService.completeAssignment(assigned, new TeamAssignPostResult(id, List.of(), List.of(name)));

        assertThat(postPlayerRepository.findAllByPostId(id)).isEmpty();
        var status = statusRepository.findByPostId(id).orElseThrow();
        assertThat(status.getCurrentStep()).isEqualTo(TRANSLATE);
        assertThat(status.getCurrentStepStatus()).isEqualTo(PostSyncStatusType.PENDING);
    }

    @Test
    void failedTranslationIsNotRetriedBeforeCooldownAndStopsAtRetryLimit() {
        Long id = save("Football news");
        var assigned = claim(id, ASSIGN, ClaimMode.NEW).orElseThrow();
        txService.completeAssignment(assigned, new TeamAssignPostResult(id, List.of(), List.of()));
        var first = claim(id, TRANSLATE, ClaimMode.NEW).orElseThrow();
        txService.failClaim(first, "translation failure");
        assertThat(claim(id, TRANSLATE, ClaimMode.RECOVERY)).isEmpty();

        for (int retry = 1; retry <= 3; retry++) {
            age(id);
            var attempt = claim(id, TRANSLATE, ClaimMode.RECOVERY).orElseThrow();
            assertThat(attempt.attempt()).isEqualTo(retry);
            txService.failClaim(attempt, "translation failure");
        }
        age(id);
        assertThat(claim(id, TRANSLATE, ClaimMode.RECOVERY)).isEmpty();
        assertThat(statusRepository.findByPostId(id).orElseThrow().getRetryCount()).isEqualTo(3);
    }

    @Test
    void staleNotificationIsMarkedFailedWithoutResending() {
        Long id = save("Football news");
        var assignment = claim(id, ASSIGN, ClaimMode.NEW).orElseThrow();
        txService.completeAssignment(assignment, new TeamAssignPostResult(id, List.of(), List.of()));
        var translation = claim(id, TRANSLATE, ClaimMode.NEW).orElseThrow();
        txService.completeTranslation(translation, TranslationResult.of(id, "축구 소식"));
        var notification = claim(id, NOTIFICATION, ClaimMode.NEW).orElseThrow();

        age(id);
        assertThat(claim(id, NOTIFICATION, ClaimMode.RECOVERY)).isEmpty();
        assertThat(claim(id, NOTIFICATION, ClaimMode.MANUAL)).isEmpty();
        assertThatThrownBy(() -> txService.completeNotification(notification))
                .isInstanceOf(IllegalStateException.class);
        var status = statusRepository.findByPostId(id).orElseThrow();
        assertThat(status.getCurrentStepStatus()).isEqualTo(PostSyncStatusType.FAILED);
        assertThat(status.getErrorMessage()).contains("manual review");
    }

    @Test
    void nonNewsIsQuarantinedInsteadOfNotifying() {
        Long id = save("No substantive football news was provided in the source.");
        assertThat(claim(id, ASSIGN, ClaimMode.NEW)).isEmpty();
        age(id);

        assertThat(txService.getRecoveryIds(ASSIGN, LocalDateTime.now().minusMinutes(5),
                LocalDateTime.now().minusMinutes(30), 3, 100)).doesNotContain(id);
        var status = statusRepository.findByPostId(id).orElseThrow();
        assertThat(status.getCurrentStepStatus()).isEqualTo(PostSyncStatusType.FAILED);
        assertThat(status.getErrorMessage()).isEqualTo("NON_NEWS_CONTENT");
    }

    private Long save(String content) {
        return txService.savePost(new PostGenerationResult(UUID.randomUUID().toString(),
                false, content, null, null, null), PostJournalist.FABRIZIO_ROMANO).getId();
    }

    private java.util.Optional<PostSaveTxService.StepClaim> claim(
            Long id, PostSyncStep step, ClaimMode mode) {
        LocalDateTime now = LocalDateTime.now();
        return txService.claimStep(id, step, mode, now.minusMinutes(5), now.minusMinutes(30), 3);
    }

    private void age(Long id) {
        new JdbcTemplate(dataSource).update(
                "UPDATE post_sync_status SET updated_at = ? WHERE post_id = ?",
                java.sql.Timestamp.valueOf(LocalDateTime.now().minusHours(1)), id);
    }
}
