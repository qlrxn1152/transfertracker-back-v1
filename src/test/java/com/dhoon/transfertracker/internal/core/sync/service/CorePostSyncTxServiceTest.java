package com.dhoon.transfertracker.internal.core.sync.service;

import com.dhoon.transfertracker.config.QueryDslConfig;
import com.dhoon.transfertracker.internal.core.domain.CorePost;
import com.dhoon.transfertracker.internal.core.repository.CorePostRepository;
import com.dhoon.transfertracker.internal.core.sync.dto.response.GeneratedCorePost;
import com.dhoon.transfertracker.internal.post.domain.PostJournalist;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.mysql.MySQLContainer;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DataJpaTest
@Testcontainers
@Import({
        CorePostSyncTxService.class,
        QueryDslConfig.class
})
@AutoConfigureTestDatabase(
        replace = AutoConfigureTestDatabase.Replace.NONE
)
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class CorePostSyncTxServiceTest {

    @Autowired
    private CorePostSyncTxService txService;

    @Autowired
    private CorePostRepository corePostRepository;

    @Container
    static MySQLContainer mysql =
            new MySQLContainer("mysql:8.4");

    @DynamicPropertySource
    static void configureProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", mysql::getJdbcUrl);
        registry.add("spring.datasource.username", mysql::getUsername);
        registry.add("spring.datasource.password", mysql::getPassword);
    }

    private static final PostJournalist JOURNALIST =
            PostJournalist.FABRIZIO_ROMANO;

    private static final Instant CREATED_AT =
            Instant.parse("2025-01-01T10:00:00Z");


    @AfterEach
    void tearDown() {
        corePostRepository.deleteAllInBatch();
    }


    @Test
    @DisplayName("가공된 게시물 한 개를 정상적으로 저장한다")
    void syncPost() {
        // given
        GeneratedCorePost post =
                createGeneratedPost("100");

        // when
        txService.syncPost(List.of(post));

        // then
        assertThat(corePostRepository.findByExternalPostId("100"))
                .isPresent();

        assertThat(corePostRepository.count())
                .isEqualTo(1);
    }


    @Test
    @DisplayName("여러 개의 가공된 게시물을 모두 저장한다")
    void syncMultiplePosts() {
        // given
        List<GeneratedCorePost> posts = List.of(
                createGeneratedPost("100"),
                createGeneratedPost("200"),
                createGeneratedPost("300")
        );

        // when
        txService.syncPost(posts);

        // then
        assertThat(corePostRepository.findAll())
                .extracting(CorePost::getExternalPostId)
                .containsExactlyInAnyOrder(
                        "100",
                        "200",
                        "300"
                );
    }


    @Test
    @DisplayName("가공된 게시물의 모든 필드를 CorePost에 정상적으로 저장한다")
    void syncPostWithCorrectFields() {
        // given
        GeneratedCorePost generatedPost =
                new GeneratedCorePost(
                        JOURNALIST,
                        "100",
                        "첼시가 선수 영입을 추진하고 있다.",
                        CREATED_AT,
                        true
                );

        // when
        txService.syncPost(List.of(generatedPost));

        // then
        CorePost savedPost =
                corePostRepository.findByExternalPostId("100")
                        .orElseThrow();

        assertThat(savedPost.getId())
                .isNotNull();

        assertThat(savedPost.getJournalist())
                .isEqualTo(JOURNALIST);

        assertThat(savedPost.getExternalPostId())
                .isEqualTo("100");

        assertThat(savedPost.getContent())
                .isEqualTo("첼시가 선수 영입을 추진하고 있다.");

        assertThat(savedPost.getExternalPostCreatedAt())
                .isEqualTo(CREATED_AT);

        assertThat(savedPost.getContentCreatedAt())
                .isNotNull();

        assertThat(savedPost.isTransferRelated())
                .isTrue();
    }


    @Test
    @DisplayName("저장할 게시물이 없으면 아무것도 저장하지 않는다")
    void syncPostWithEmptyPosts() {
        // when
        txService.syncPost(List.of());

        // then
        assertThat(corePostRepository.count())
                .isZero();
    }


    @Test
    @DisplayName("이미 존재하는 외부 게시물 ID를 저장하면 예외가 발생한다")
    void syncDuplicatePost() {
        // given
        txService.syncPost(
                List.of(createGeneratedPost("100"))
        );

        // when & then
        assertThatThrownBy(() ->
                txService.syncPost(
                        List.of(createGeneratedPost("100"))
                )
        ).isInstanceOf(DataIntegrityViolationException.class);

        assertThat(corePostRepository.count())
                .isEqualTo(1);
    }


    @Test
    @DisplayName("배치 저장 중 하나라도 실패하면 해당 배치 전체를 롤백한다")
    void rollbackAllPostsWhenBatchFails() {
        // given
        txService.syncPost(
                List.of(createGeneratedPost("200"))
        );

        List<GeneratedCorePost> posts = List.of(
                createGeneratedPost("100"),
                createGeneratedPost("300"),
                createGeneratedPost("200")
        );

        // when & then
        assertThatThrownBy(() ->
                txService.syncPost(posts)
        ).isInstanceOf(DataIntegrityViolationException.class);

        // 이번 트랜잭션에서 저장하려던 게시물은 롤백
        assertThat(corePostRepository.findByExternalPostId("100"))
                .isEmpty();

        assertThat(corePostRepository.findByExternalPostId("300"))
                .isEmpty();

        // 이전 트랜잭션에서 저장한 게시물은 유지
        assertThat(corePostRepository.findByExternalPostId("200"))
                .isPresent();

        assertThat(corePostRepository.count())
                .isEqualTo(1);
    }


    // ==================================================
    // Test Fixture
    // ==================================================

    private GeneratedCorePost createGeneratedPost(
            String externalPostId
    ) {
        return new GeneratedCorePost(
                JOURNALIST,
                externalPostId,
                "content-" + externalPostId,
                CREATED_AT,
                true
        );
    }
}