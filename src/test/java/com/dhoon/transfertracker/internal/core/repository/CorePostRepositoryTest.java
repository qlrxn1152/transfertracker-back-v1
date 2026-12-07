package com.dhoon.transfertracker.internal.core.repository;

import com.dhoon.transfertracker.config.QueryDslConfig;
import com.dhoon.transfertracker.internal.core.domain.ClassificationStatus;
import com.dhoon.transfertracker.internal.core.domain.CorePost;
import com.dhoon.transfertracker.internal.post.domain.PostJournalist;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.mysql.MySQLContainer;

import java.time.Instant;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DataJpaTest
@Testcontainers
@Import(QueryDslConfig.class)
@AutoConfigureTestDatabase(
        replace = AutoConfigureTestDatabase.Replace.NONE
)
class CorePostRepositoryTest {

    @Container
    static MySQLContainer mysql =
            new MySQLContainer("mysql:8.4");

    @DynamicPropertySource
    static void configureProperties(
            DynamicPropertyRegistry registry
    ) {
        registry.add(
                "spring.datasource.url",
                mysql::getJdbcUrl
        );

        registry.add(
                "spring.datasource.username",
                mysql::getUsername
        );

        registry.add(
                "spring.datasource.password",
                mysql::getPassword
        );
    }

    @Autowired
    private CorePostRepository corePostRepository;

    @Autowired
    private EntityManager em;

    private static final PostJournalist JOURNALIST =
            PostJournalist.FABRIZIO_ROMANO;

    private static final Instant CREATED_AT =
            Instant.parse("2025-01-01T10:00:00Z");


    // ==================================================
    // 게시물 저장
    // ==================================================

    @Test
    @DisplayName("게시물을 정상적으로 저장한다")
    void savePost() {
        // given
        CorePost post = createPost("100");

        // when
        CorePost savedPost = corePostRepository.save(post);

        em.flush();
        em.clear();

        // then
        assertThat(savedPost.getId())
                .isNotNull();

        assertThat(
                corePostRepository.findById(savedPost.getId())
        ).isPresent();
    }


    @Test
    @DisplayName("게시물의 모든 필드를 정상적으로 저장한다")
    void savePostWithCorrectFields() {
        // given
        CorePost post = createPost("100");

        // when
        corePostRepository.save(post);

        em.flush();
        em.clear();

        // then
        CorePost savedPost = corePostRepository
                .findById(post.getId())
                .orElseThrow();

        assertThat(savedPost.getId())
                .isNotNull();

        assertThat(savedPost.getJournalist())
                .isEqualTo(JOURNALIST);

        assertThat(savedPost.getContent())
                .isEqualTo("content-100");

        assertThat(savedPost.getExternalPostId())
                .isEqualTo("100");

        assertThat(savedPost.getExternalPostCreatedAt())
                .isEqualTo(CREATED_AT);

        assertThat(savedPost.getContentCreatedAt())
                .isNotNull();

        assertThat(savedPost.isTransferRelated())
                .isTrue();

        assertThat(savedPost.getClassificationStatus())
                .isEqualTo(ClassificationStatus.PENDING);
    }


    @Test
    @DisplayName("여러 게시물을 정상적으로 저장한다")
    void saveMultiplePosts() {
        // given
        List<CorePost> posts = List.of(
                createPost("100"),
                createPost("200"),
                createPost("300")
        );

        // when
        corePostRepository.saveAll(posts);

        em.flush();
        em.clear();

        // then
        assertThat(corePostRepository.findAll())
                .hasSize(3)
                .extracting(CorePost::getExternalPostId)
                .containsExactlyInAnyOrder(
                        "100",
                        "200",
                        "300"
                );
    }


    // ==================================================
    // 게시물 조회
    // ==================================================

    @Test
    @DisplayName("게시물 ID로 게시물을 조회한다")
    void findPostById() {
        // given
        CorePost post = corePostRepository.save(
                createPost("100")
        );

        em.flush();
        em.clear();

        // when & then
        assertThat(corePostRepository.findById(post.getId()))
                .hasValueSatisfying(foundPost -> {
                    assertThat(foundPost.getId())
                            .isEqualTo(post.getId());

                    assertThat(foundPost.getExternalPostId())
                            .isEqualTo("100");
                });
    }


    @Test
    @DisplayName("존재하지 않는 게시물 ID로 조회하면 빈 Optional을 반환한다")
    void findPostByInvalidId() {
        // when & then
        assertThat(corePostRepository.findById(Long.MAX_VALUE))
                .isEmpty();
    }


    @Test
    @DisplayName("외부 게시물 ID로 게시물을 조회한다")
    void findPostByExternalPostId() {
        // given
        corePostRepository.save(createPost("100"));

        em.flush();
        em.clear();

        // when & then
        assertThat(
                corePostRepository.findByExternalPostId("100")
        ).hasValueSatisfying(post -> {
            assertThat(post.getExternalPostId())
                    .isEqualTo("100");

            assertThat(post.getContent())
                    .isEqualTo("content-100");
        });
    }


    @Test
    @DisplayName("존재하지 않는 외부 게시물 ID로 조회하면 빈 Optional을 반환한다")
    void findPostByInvalidExternalPostId() {
        // when & then
        assertThat(
                corePostRepository.findByExternalPostId("999")
        ).isEmpty();
    }


    // ==================================================
    // 게시물 존재 여부
    // ==================================================

    @Test
    @DisplayName("이미 저장된 외부 게시물 ID의 존재 여부를 확인한다")
    void existsByExternalPostId() {
        // given
        corePostRepository.save(createPost("100"));

        em.flush();
        em.clear();

        // when & then
        assertThat(
                corePostRepository.existsByExternalPostId("100")
        ).isTrue();
    }


    @Test
    @DisplayName("저장되지 않은 외부 게시물 ID는 존재하지 않는다")
    void notExistsByExternalPostId() {
        // when & then
        assertThat(
                corePostRepository.existsByExternalPostId("999")
        ).isFalse();
    }


    // ==================================================
    // 기존 게시물 ID 일괄 조회
    // ==================================================

    @Test
    @DisplayName("외부 게시물 ID 목록 중 이미 저장된 게시물 ID만 조회한다")
    void findExistingExternalPostIds() {
        // given
        corePostRepository.saveAll(List.of(
                createPost("100"),
                createPost("200"),
                createPost("300")
        ));

        em.flush();
        em.clear();

        List<String> externalPostIds = List.of(
                "100",
                "200",
                "400",
                "500"
        );

        // when
        Set<String> existingIds =
                corePostRepository.findExistingExternalPostIds(
                        externalPostIds
                );

        // then
        assertThat(existingIds)
                .containsExactlyInAnyOrder("100", "200");
    }


    // ==================================================
    // UNIQUE 제약조건
    // ==================================================

    @Test
    @DisplayName("동일한 외부 게시물 ID를 가진 게시물을 중복 저장할 수 없다")
    void saveDuplicateExternalPostId() {
        // given
        corePostRepository.saveAndFlush(
                createPost("100")
        );

        em.clear();

        CorePost duplicatePost = CorePost.createPost(
                JOURNALIST,
                "duplicate-content",
                "100",
                CREATED_AT,
                true
        );

        // when & then
        assertThatThrownBy(() ->
                corePostRepository.saveAndFlush(duplicatePost)
        ).isInstanceOf(DataIntegrityViolationException.class);
    }


    // ==================================================
    // ClassificationStatus 최초 저장
    // ==================================================

    @Test
    @DisplayName("게시물을 최초 저장하면 PENDING 상태로 저장된다")
    void savePostWithPendingClassificationStatus() {
        // given
        CorePost post = createPost("100");

        // when
        corePostRepository.save(post);

        em.flush();
        em.clear();

        // then
        CorePost savedPost = corePostRepository
                .findById(post.getId())
                .orElseThrow();

        assertThat(savedPost.getClassificationStatus())
                .isEqualTo(ClassificationStatus.PENDING);
    }


    // ==================================================
    // ClassificationStatus 분류 완료
    // ==================================================

    @Test
    @DisplayName("게시물 분류가 완료되면 COMPLETED 상태로 저장된다")
    void updateCompletedClassificationStatus() {
        // given
        CorePost post = corePostRepository.save(
                createPost("100")
        );

        em.flush();
        em.clear();

        CorePost savedPost = corePostRepository
                .findById(post.getId())
                .orElseThrow();

        // when
        savedPost.completeClassification();

        em.flush();
        em.clear();

        // then
        CorePost updatedPost = corePostRepository
                .findById(post.getId())
                .orElseThrow();

        assertThat(updatedPost.getClassificationStatus())
                .isEqualTo(ClassificationStatus.COMPLETED);
    }


    // ==================================================
    // ClassificationStatus 분류 실패
    // ==================================================

    @Test
    @DisplayName("게시물 분류에 실패하면 FAILED 상태로 저장된다")
    void updateFailedClassificationStatus() {
        // given
        CorePost post = corePostRepository.save(
                createPost("100")
        );

        em.flush();
        em.clear();

        CorePost savedPost = corePostRepository
                .findById(post.getId())
                .orElseThrow();

        // when
        savedPost.failClassification();

        em.flush();
        em.clear();

        // then
        CorePost updatedPost = corePostRepository
                .findById(post.getId())
                .orElseThrow();

        assertThat(updatedPost.getClassificationStatus())
                .isEqualTo(ClassificationStatus.FAILED);
    }


    // ==================================================
    // ClassificationStatus 재처리
    // ==================================================

    @Test
    @DisplayName("분류에 실패한 게시물을 재처리하면 PENDING 상태로 저장된다")
    void updatePendingClassificationStatus() {
        // given
        CorePost post = createPost("100");

        post.failClassification();

        corePostRepository.save(post);

        em.flush();
        em.clear();

        CorePost savedPost = corePostRepository
                .findById(post.getId())
                .orElseThrow();

        assertThat(savedPost.getClassificationStatus())
                .isEqualTo(ClassificationStatus.FAILED);

        // when
        savedPost.retryClassification();

        em.flush();
        em.clear();

        // then
        CorePost updatedPost = corePostRepository
                .findById(post.getId())
                .orElseThrow();

        assertThat(updatedPost.getClassificationStatus())
                .isEqualTo(ClassificationStatus.PENDING);
    }


    // ==================================================
    // ClassificationStatus 완료 상태 보호
    // ==================================================

    @Test
    @DisplayName("분류가 완료된 게시물은 실패 및 재처리 요청에도 COMPLETED 상태를 유지한다")
    void preserveCompletedClassificationStatus() {
        // given
        CorePost post = createPost("100");

        post.completeClassification();

        corePostRepository.save(post);

        em.flush();
        em.clear();

        CorePost savedPost = corePostRepository
                .findById(post.getId())
                .orElseThrow();

        assertThat(savedPost.getClassificationStatus())
                .isEqualTo(ClassificationStatus.COMPLETED);

        // when
        savedPost.failClassification();
        savedPost.retryClassification();

        em.flush();
        em.clear();

        // then
        CorePost updatedPost = corePostRepository
                .findById(post.getId())
                .orElseThrow();

        assertThat(updatedPost.getClassificationStatus())
                .isEqualTo(ClassificationStatus.COMPLETED);
    }


    // ==================================================
    // Test Fixture
    // ==================================================

    private CorePost createPost(String externalPostId) {
        return CorePost.createPost(
                JOURNALIST,
                "content-" + externalPostId,
                externalPostId,
                CREATED_AT,
                true
        );
    }
}