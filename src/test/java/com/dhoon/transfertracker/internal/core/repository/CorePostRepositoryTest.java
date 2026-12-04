package com.dhoon.transfertracker.internal.core.repository;

import com.dhoon.transfertracker.TransferTrackerApplication;
import com.dhoon.transfertracker.config.QueryDslConfig;
import com.dhoon.transfertracker.internal.core.domain.CorePost;
import com.dhoon.transfertracker.internal.post.domain.PostJournalist;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.mysql.MySQLContainer;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

@DataJpaTest
@Testcontainers
@ActiveProfiles("test")
@ContextConfiguration(classes = TransferTrackerApplication.class)
@AutoConfigureTestDatabase(
        replace = AutoConfigureTestDatabase.Replace.NONE
)
@Import(QueryDslConfig.class)
class CorePostRepositoryTest {

    @Container
    static final MySQLContainer MYSQL =
            new MySQLContainer("mysql:8.4")
                    .withDatabaseName("transfertracker")
                    .withUsername("test")
                    .withPassword("test");

    @DynamicPropertySource
    static void configureProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", MYSQL::getJdbcUrl);
        registry.add("spring.datasource.username", MYSQL::getUsername);
        registry.add("spring.datasource.password", MYSQL::getPassword);

        registry.add("spring.jpa.hibernate.ddl-auto", () -> "validate");
        registry.add("spring.flyway.enabled", () -> true);
        registry.add(
                "spring.jpa.properties.hibernate.jdbc.time_zone",
                () -> "UTC"
        );
    }

    @Autowired
    private CorePostRepository corePostRepository;

    @Autowired
    private EntityManager em;

    private static final PostJournalist JOURNALIST =
            PostJournalist.FABRIZIO_ROMANO;

    private static final Instant EXTERNAL_POST_CREATED_AT =
            Instant.parse("2025-01-01T10:00:00.123456Z");

    // =========================================================
    // 저장 및 컬럼 매핑
    // =========================================================

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    @DisplayName("게시물을 저장하고 모든 필드의 매핑을 검증한다")
    void savePost(boolean transferRelated) {
        // given
        CorePost post = createPost(
                JOURNALIST,
                "게시물 내용",
                "external-1",
                transferRelated
        );

        Instant contentCreatedAt = post.getContentCreatedAt();

        // when
        CorePost savedPost =
                corePostRepository.saveAndFlush(post);

        Long postId = savedPost.getId();

        em.clear();

        // then
        CorePost foundPost = corePostRepository.findById(postId)
                .orElseThrow();

        assertThat(foundPost.getId())
                .isEqualTo(postId);

        assertThat(foundPost.getJournalist())
                .isEqualTo(JOURNALIST);

        assertThat(foundPost.getContent())
                .isEqualTo("게시물 내용");

        assertThat(foundPost.getExternalPostId())
                .isEqualTo("external-1");

        assertThat(foundPost.getExternalPostCreatedAt())
                .isEqualTo(EXTERNAL_POST_CREATED_AT);

        assertThat(foundPost.isTransferRelated())
                .isEqualTo(transferRelated);

        assertThat(foundPost.getContentCreatedAt())
                .isCloseTo(
                        contentCreatedAt,
                        within(1, ChronoUnit.MICROS)
                );
    }

    @Test
    @DisplayName("500자를 초과하는 게시물 내용을 저장할 수 있다")
    void saveLongContent() {
        // given
        String content = "축구 이적 소식입니다. ".repeat(100);

        assertThat(content.length()).isGreaterThan(500);

        CorePost post = createPost(
                JOURNALIST,
                content,
                "external-long-content",
                true
        );

        // when
        Long postId = corePostRepository.saveAndFlush(post)
                .getId();

        em.clear();

        // then
        CorePost foundPost = corePostRepository.findById(postId)
                .orElseThrow();

        assertThat(foundPost.getContent()).isEqualTo(content);
    }

    @Test
    @DisplayName("게시물을 저장하면 서로 다른 PK가 생성된다")
    void generatePostId() {
        // given
        CorePost post1 = createPost(
                JOURNALIST, "content-1", "external-1", false
        );

        CorePost post2 = createPost(
                JOURNALIST, "content-2", "external-2", false
        );

        // when
        corePostRepository.saveAndFlush(post1);
        corePostRepository.saveAndFlush(post2);

        // then
        assertThat(post1.getId()).isNotNull();
        assertThat(post2.getId()).isNotNull();

        assertThat(post1.getId())
                .isNotEqualTo(post2.getId());
    }

    // =========================================================
    // Unique Constraint
    // =========================================================

    @Test
    @DisplayName("동일한 외부 게시물 ID를 중복 저장할 수 없다")
    void saveDuplicateExternalPostId() {
        // given
        savePost(
                JOURNALIST,
                "content-1",
                "duplicate-id",
                false
        );

        CorePost duplicatePost = createPost(
                JOURNALIST,
                "content-2",
                "duplicate-id",
                true
        );

        // when & then
        assertThatThrownBy(() ->
                corePostRepository.saveAndFlush(duplicatePost)
        )
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasStackTraceContaining(
                        "uk_core_post_external_post_id"
                );
    }

    // =========================================================
    // PK 단건 조회
    // =========================================================

    @Test
    @DisplayName("게시물 PK를 통해 게시물을 조회할 수 있다")
    void findById() {
        // given
        CorePost post = savePost(
                JOURNALIST,
                "content",
                "external-1",
                false
        );

        em.clear();

        // when
        Optional<CorePost> result =
                corePostRepository.findById(post.getId());

        // then
        assertThat(result).isPresent();

        assertThat(result.orElseThrow().getExternalPostId())
                .isEqualTo("external-1");
    }

    @Test
    @DisplayName("존재하지 않는 게시물 PK를 조회하면 Optional.empty를 반환한다")
    void findByNotExistingId() {
        // when
        Optional<CorePost> result =
                corePostRepository.findById(Long.MAX_VALUE);

        // then
        assertThat(result).isEmpty();
    }

    // =========================================================
    // 외부 게시물 ID 조회
    // =========================================================

    @Test
    @DisplayName("외부 게시물 ID를 통해 게시물을 조회할 수 있다")
    void findByExternalPostId() {
        // given
        CorePost post = savePost(
                JOURNALIST,
                "content",
                "external-1",
                true
        );

        em.clear();

        // when
        Optional<CorePost> result =
                corePostRepository.findByExternalPostId("external-1");

        // then
        assertThat(result).isPresent();

        assertThat(result.orElseThrow().getId())
                .isEqualTo(post.getId());
    }

    @Test
    @DisplayName("존재하지 않는 외부 게시물 ID를 조회하면 Optional.empty를 반환한다")
    void findByNotExistingExternalPostId() {
        // when
        Optional<CorePost> result =
                corePostRepository.findByExternalPostId("not-existing");

        // then
        assertThat(result).isEmpty();
    }

    // =========================================================
    // 외부 게시물 존재 여부
    // =========================================================

    @Test
    @DisplayName("외부 게시물 ID가 존재하면 true를 반환한다")
    void existsByExternalPostId() {
        // given
        savePost(
                JOURNALIST,
                "content",
                "external-1",
                false
        );

        em.clear();

        // when
        boolean exists =
                corePostRepository.existsByExternalPostId("external-1");

        // then
        assertThat(exists).isTrue();
    }

    @Test
    @DisplayName("외부 게시물 ID가 존재하지 않으면 false를 반환한다")
    void notExistsByExternalPostId() {
        // when
        boolean exists =
                corePostRepository.existsByExternalPostId("not-existing");

        // then
        assertThat(exists).isFalse();
    }

    // =========================================================
    // Test Fixture
    // =========================================================

    private CorePost createPost(
            PostJournalist journalist,
            String content,
            String externalPostId,
            boolean transferRelated
    ) {
        return CorePost.createPost(
                journalist,
                content,
                externalPostId,
                EXTERNAL_POST_CREATED_AT,
                transferRelated
        );
    }

    private CorePost savePost(
            PostJournalist journalist,
            String content,
            String externalPostId,
            boolean transferRelated
    ) {
        CorePost post = createPost(
                journalist,
                content,
                externalPostId,
                transferRelated
        );

        return corePostRepository.saveAndFlush(post);
    }
}