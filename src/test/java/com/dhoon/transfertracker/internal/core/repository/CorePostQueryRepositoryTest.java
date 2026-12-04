package com.dhoon.transfertracker.internal.core.repository;

import com.dhoon.transfertracker.TransferTrackerApplication;
import com.dhoon.transfertracker.config.QueryDslConfig;
import com.dhoon.transfertracker.internal.core.domain.CorePost;
import com.dhoon.transfertracker.internal.core.query.dto.request.CorePostSearchCondition;
import com.dhoon.transfertracker.internal.post.domain.PostJournalist;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Slice;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.mysql.MySQLContainer;

import java.time.Instant;
import java.util.Arrays;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@Testcontainers
@ActiveProfiles("test")
@ContextConfiguration(classes = TransferTrackerApplication.class)
@AutoConfigureTestDatabase(
        replace = AutoConfigureTestDatabase.Replace.NONE
)
@Import(QueryDslConfig.class)
class CorePostQueryRepositoryTest {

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

    private static final PostJournalist OTHER_JOURNALIST =
            Arrays.stream(PostJournalist.values())
                    .filter(journalist -> journalist != JOURNALIST)
                    .findFirst()
                    .orElseThrow();

    private static final Instant EXTERNAL_POST_CREATED_AT =
            Instant.parse("2025-01-01T10:00:00Z");

    private static final PageRequest PAGEABLE =
            PageRequest.of(0, 20);

    private static final CorePostSearchCondition EMPTY_CONDITION =
            new CorePostSearchCondition(null, null, null);

    @BeforeEach
    void setUp() {
        savePost(JOURNALIST,
                "Chelsea transfer news", "external-1", true);

        savePost(JOURNALIST,
                "Chelsea match news", "external-2", false);

        savePost(JOURNALIST,
                "Liverpool transfer news", "external-3", true);

        savePost(OTHER_JOURNALIST,
                "Chelsea transfer news", "external-4", true);

        savePost(OTHER_JOURNALIST,
                "Liverpool match news", "external-5", false);

        savePost(OTHER_JOURNALIST,
                "Arsenal transfer news", "external-6", true);

        em.flush();
        em.clear();
    }

    // =========================================================
    // 단일 검색 조건
    // =========================================================

    @Test
    @DisplayName("검색 조건이 없으면 전체 게시물을 조회한다")
    void searchWithoutCondition() {
        // when
        Slice<CorePost> result =
                corePostRepository.search(EMPTY_CONDITION, PAGEABLE);

        // then
        assertThat(result.getContent()).hasSize(6);
        assertThat(result.hasNext()).isFalse();
    }

    @Test
    @DisplayName("특정 기자의 게시물만 조회한다")
    void searchByJournalist() {
        // given
        CorePostSearchCondition condition =
                new CorePostSearchCondition(JOURNALIST, null, null);

        // when
        Slice<CorePost> result =
                corePostRepository.search(condition, PAGEABLE);

        // then
        assertExternalPostIds(
                result, "external-1", "external-2", "external-3"
        );

        assertThat(result.hasNext()).isFalse();
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    @DisplayName("이적 여부에 해당하는 게시물만 조회한다")
    void searchByTransferRelated(boolean transferRelated) {
        // given
        CorePostSearchCondition condition =
                new CorePostSearchCondition(null, transferRelated, null);

        // when
        Slice<CorePost> result =
                corePostRepository.search(condition, PAGEABLE);

        // then
        assertThat(result.getContent())
                .hasSize(transferRelated ? 4 : 2)
                .allSatisfy(post ->
                        assertThat(post.isTransferRelated())
                                .isEqualTo(transferRelated)
                );

        if (transferRelated) {
            assertExternalPostIds(
                    result,
                    "external-1", "external-3",
                    "external-4", "external-6"
            );
        } else {
            assertExternalPostIds(
                    result, "external-2", "external-5"
            );
        }

        assertThat(result.hasNext()).isFalse();
    }

    // =========================================================
    // 키워드 검색
    // =========================================================

    @ParameterizedTest
    @ValueSource(strings = {
            "Chelsea",
            "CHELSEA",
            "chelsea",
            "ChElSeA",
            " Chelsea "
    })
    @DisplayName("검색어의 대소문자와 앞뒤 공백을 무시한다")
    void searchByKeyword(String keyword) {
        // given
        CorePostSearchCondition condition =
                new CorePostSearchCondition(null, null, keyword);

        // when
        Slice<CorePost> result =
                corePostRepository.search(condition, PAGEABLE);

        // then
        assertExternalPostIds(
                result, "external-1", "external-2", "external-4"
        );

        assertThat(result.hasNext()).isFalse();
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "   ", "\t", "\n"})
    @DisplayName("검색어가 null 또는 공백이면 검색 조건에서 제외한다")
    void searchWithBlankKeyword(String keyword) {
        // given
        CorePostSearchCondition condition =
                new CorePostSearchCondition(null, null, keyword);

        // when
        Slice<CorePost> result =
                corePostRepository.search(condition, PAGEABLE);

        // then
        assertThat(result.getContent()).hasSize(6);
        assertThat(result.hasNext()).isFalse();
    }

    @Test
    @DisplayName("검색어와 일치하는 게시물이 없으면 빈 Slice를 반환한다")
    void searchWithNotMatchingKeyword() {
        // given
        CorePostSearchCondition condition =
                new CorePostSearchCondition(null, null, "Barcelona");

        // when
        Slice<CorePost> result =
                corePostRepository.search(condition, PAGEABLE);

        // then
        assertThat(result.getContent()).isEmpty();
        assertThat(result.hasNext()).isFalse();
        assertThat(result.isLast()).isTrue();
    }

    // =========================================================
    // 복합 검색 조건
    // =========================================================

    @Test
    @DisplayName("기자와 이적 여부 조건을 함께 적용한다")
    void searchByJournalistAndTransferRelated() {
        // given
        CorePostSearchCondition condition =
                new CorePostSearchCondition(JOURNALIST, true, null);

        // when
        Slice<CorePost> result =
                corePostRepository.search(condition, PAGEABLE);

        // then
        assertExternalPostIds(result, "external-1", "external-3");
    }

    @Test
    @DisplayName("기자와 키워드 조건을 함께 적용한다")
    void searchByJournalistAndKeyword() {
        // given
        CorePostSearchCondition condition =
                new CorePostSearchCondition(JOURNALIST, null, "Chelsea");

        // when
        Slice<CorePost> result =
                corePostRepository.search(condition, PAGEABLE);

        // then
        assertExternalPostIds(result, "external-1", "external-2");
    }

    @Test
    @DisplayName("이적 여부와 키워드 조건을 함께 적용한다")
    void searchByTransferRelatedAndKeyword() {
        // given
        CorePostSearchCondition condition =
                new CorePostSearchCondition(null, true, "Chelsea");

        // when
        Slice<CorePost> result =
                corePostRepository.search(condition, PAGEABLE);

        // then
        assertExternalPostIds(result, "external-1", "external-4");
    }

    @ParameterizedTest
    @CsvSource({
            "true, external-1",
            "false, external-2"
    })
    @DisplayName("모든 검색 조건을 AND로 적용한다")
    void searchByAllConditions(
            boolean transferRelated,
            String expectedId
    ) {
        // given
        CorePostSearchCondition condition =
                new CorePostSearchCondition(
                        JOURNALIST, transferRelated, "Chelsea"
                );

        // when
        Slice<CorePost> result =
                corePostRepository.search(condition, PAGEABLE);

        // then
        assertExternalPostIds(result, expectedId);
        assertThat(result.hasNext()).isFalse();
    }

    @Test
    @DisplayName("모든 검색 조건에 일치하는 게시물이 없으면 빈 Slice를 반환한다")
    void searchByAllConditionsWithEmptyResult() {
        // given
        CorePostSearchCondition condition =
                new CorePostSearchCondition(
                        JOURNALIST, false, "Liverpool"
                );

        // when
        Slice<CorePost> result =
                corePostRepository.search(condition, PAGEABLE);

        // then
        assertThat(result.getContent()).isEmpty();
        assertThat(result.hasNext()).isFalse();
    }

    // =========================================================
    // Slice Pagination
    // =========================================================

    @ParameterizedTest
    @CsvSource({
            "5, 5, true",
            "6, 6, false",
            "7, 6, false"
    })
    @DisplayName("페이지 크기에 따라 다음 페이지 존재 여부를 판단한다")
    void searchHasNext(
            int pageSize,
            int expectedSize,
            boolean expectedHasNext
    ) {
        // given
        PageRequest pageable = PageRequest.of(0, pageSize);

        // when
        Slice<CorePost> result =
                corePostRepository.search(EMPTY_CONDITION, pageable);

        // then
        assertThat(result.getContent()).hasSize(expectedSize);
        assertThat(result.hasNext()).isEqualTo(expectedHasNext);
        assertThat(result.isLast()).isEqualTo(!expectedHasNext);
    }

    @Test
    @DisplayName("추가 조회한 게시물은 응답 목록에서 제외한다")
    void searchWithoutExtraPost() {
        // given
        PageRequest pageable = PageRequest.of(0, 2);

        // when
        Slice<CorePost> result =
                corePostRepository.search(EMPTY_CONDITION, pageable);

        // then
        assertThat(result.getContent()).hasSize(2);
        assertThat(result.getNumberOfElements()).isEqualTo(2);
        assertThat(result.hasNext()).isTrue();
    }

    @Test
    @DisplayName("검색 조건에 해당하는 게시물을 기준으로 hasNext를 판단한다")
    void searchHasNextWithCondition() {
        // given
        CorePostSearchCondition condition =
                new CorePostSearchCondition(null, true, null);

        PageRequest pageable = PageRequest.of(0, 3);

        // when
        Slice<CorePost> result =
                corePostRepository.search(condition, pageable);

        // then
        assertThat(result.getContent())
                .hasSize(3)
                .allSatisfy(post ->
                        assertThat(post.isTransferRelated()).isTrue()
                );

        assertThat(result.hasNext()).isTrue();
    }

    @Test
    @DisplayName("전체 DB에 다른 게시물이 있어도 검색 결과가 페이지 크기와 같으면 hasNext는 false다")
    void searchHasNoNextWithCondition() {
        // given
        CorePostSearchCondition condition =
                new CorePostSearchCondition(null, true, null);

        PageRequest pageable = PageRequest.of(0, 4);

        // when
        Slice<CorePost> result =
                corePostRepository.search(condition, pageable);

        // then
        assertThat(result.getContent()).hasSize(4);
        assertThat(result.hasNext()).isFalse();
    }

    @Test
    @DisplayName("마지막 페이지에서는 남은 게시물만 반환한다")
    void searchLastPage() {
        // given
        PageRequest pageable = PageRequest.of(1, 4);

        // when
        Slice<CorePost> result =
                corePostRepository.search(EMPTY_CONDITION, pageable);

        // then
        assertThat(result.getContent()).hasSize(2);

        assertThat(result.getNumber()).isEqualTo(1);
        assertThat(result.getSize()).isEqualTo(4);
        assertThat(result.hasPrevious()).isTrue();

        assertThat(result.hasNext()).isFalse();
        assertThat(result.isLast()).isTrue();
    }

    @Test
    @DisplayName("페이지 범위를 초과하면 빈 Slice를 반환한다")
    void searchOutOfRangePage() {
        // given
        PageRequest pageable = PageRequest.of(10, 2);

        // when
        Slice<CorePost> result =
                corePostRepository.search(EMPTY_CONDITION, pageable);

        // then
        assertThat(result.getContent()).isEmpty();
        assertThat(result.hasNext()).isFalse();
    }

    // =========================================================
    // 정렬
    // =========================================================

    @Test
    @DisplayName("게시물 등록 시간이 최신인 순서대로 조회한다")
    void searchOrderByContentCreatedAtDesc() {
        // given
        updateContentCreatedAt(
                "external-1",
                Instant.parse("2025-01-02T12:00:00Z")
        );

        updateContentCreatedAt(
                "external-2",
                Instant.parse("2025-01-02T11:00:00Z")
        );

        updateContentCreatedAt(
                "external-3",
                Instant.parse("2025-01-02T13:00:00Z")
        );

        em.clear();

        CorePostSearchCondition condition =
                new CorePostSearchCondition(JOURNALIST, null, null);

        // when
        Slice<CorePost> result =
                corePostRepository.search(condition, PAGEABLE);

        // then
        assertThat(result.getContent())
                .extracting(CorePost::getExternalPostId)
                .containsExactly(
                        "external-3",
                        "external-1",
                        "external-2"
                );
    }

    @Test
    @DisplayName("등록 시간이 동일하면 PK가 큰 순서대로 조회한다")
    void searchOrderByIdDescWhenSameTime() {
        // given
        Instant sameTime =
                Instant.parse("2025-01-02T10:00:00Z");

        updateContentCreatedAt("external-1", sameTime);
        updateContentCreatedAt("external-2", sameTime);
        updateContentCreatedAt("external-3", sameTime);

        em.clear();

        CorePostSearchCondition condition =
                new CorePostSearchCondition(JOURNALIST, null, null);

        // when
        Slice<CorePost> result =
                corePostRepository.search(condition, PAGEABLE);

        // then
        assertThat(result.getContent())
                .extracting(CorePost::getExternalPostId)
                .containsExactly(
                        "external-3",
                        "external-2",
                        "external-1"
                );
    }

    @Test
    @DisplayName("데이터 변경이 없으면 서로 다른 페이지에서 게시물이 중복 조회되지 않는다")
    void searchWithoutDuplicateBetweenPages() {
        // given
        Instant sameTime =
                Instant.parse("2025-01-02T10:00:00Z");

        for (int i = 1; i <= 6; i++) {
            updateContentCreatedAt("external-" + i, sameTime);
        }

        em.clear();

        // when
        Slice<CorePost> firstSlice =
                corePostRepository.search(
                        EMPTY_CONDITION,
                        PageRequest.of(0, 3)
                );

        Slice<CorePost> secondSlice =
                corePostRepository.search(
                        EMPTY_CONDITION,
                        PageRequest.of(1, 3)
                );

        // then
        assertThat(firstSlice.getContent())
                .extracting(CorePost::getExternalPostId)
                .containsExactly(
                        "external-6", "external-5", "external-4"
                );

        assertThat(secondSlice.getContent())
                .extracting(CorePost::getExternalPostId)
                .containsExactly(
                        "external-3", "external-2", "external-1"
                );

        assertThat(firstSlice.hasNext()).isTrue();
        assertThat(secondSlice.hasNext()).isFalse();
    }

    // =========================================================
    // Test Fixture
    // =========================================================

    private CorePost savePost(
            PostJournalist journalist,
            String content,
            String externalPostId,
            boolean transferRelated
    ) {
        CorePost post = CorePost.createPost(
                journalist,
                content,
                externalPostId,
                EXTERNAL_POST_CREATED_AT,
                transferRelated
        );

        return corePostRepository.save(post);
    }

    private void assertExternalPostIds(
            Slice<CorePost> result,
            String... expectedIds
    ) {
        assertThat(result.getContent())
                .extracting(CorePost::getExternalPostId)
                .containsExactlyInAnyOrder(expectedIds);
    }

    private void updateContentCreatedAt(
            String externalPostId,
            Instant contentCreatedAt
    ) {
        em.createQuery("""
                update CorePost p
                set p.contentCreatedAt = :contentCreatedAt
                where p.externalPostId = :externalPostId
                """)
                .setParameter("contentCreatedAt", contentCreatedAt)
                .setParameter("externalPostId", externalPostId)
                .executeUpdate();
    }
}