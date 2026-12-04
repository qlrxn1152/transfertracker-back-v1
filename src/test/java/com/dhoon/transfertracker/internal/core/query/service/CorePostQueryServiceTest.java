package com.dhoon.transfertracker.internal.core.query.service;

import com.dhoon.transfertracker.internal.core.domain.CorePost;
import com.dhoon.transfertracker.internal.core.exception.NotFoundCorePostException;
import com.dhoon.transfertracker.internal.core.query.dto.request.CorePostSearchCondition;
import com.dhoon.transfertracker.internal.core.query.dto.response.CorePostResponse;
import com.dhoon.transfertracker.internal.core.query.dto.response.CorePostSliceResponse;
import com.dhoon.transfertracker.internal.core.repository.CorePostRepository;
import com.dhoon.transfertracker.internal.post.domain.PostJournalist;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Slice;
import org.springframework.data.domain.SliceImpl;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CorePostQueryServiceTest {

    @Mock
    private CorePostRepository corePostRepository;

    @InjectMocks
    private CorePostQueryService corePostQueryService;

    private static final PostJournalist JOURNALIST =
            PostJournalist.FABRIZIO_ROMANO;

    private static final Instant EXTERNAL_POST_CREATED_AT =
            Instant.parse("2025-01-01T10:00:00Z");

    private static final CorePostSearchCondition EMPTY_CONDITION =
            new CorePostSearchCondition(null, null, null);

    // =========================================================
    // 단건 조회
    // =========================================================

    @Test
    @DisplayName("게시물 ID를 통해 게시물을 조회할 수 있다")
    void getPost() {
        // given
        Long postId = 1L;

        CorePost post = createPost(
                postId,
                "Chelsea transfer news",
                "external-1",
                true
        );

        when(corePostRepository.findById(postId))
                .thenReturn(Optional.of(post));

        // when
        CorePostResponse result =
                corePostQueryService.getPost(postId);

        // then
        assertThat(result.postId()).isEqualTo(postId);

        assertThat(result.journalist())
                .isEqualTo(JOURNALIST);

        assertThat(result.content())
                .isEqualTo("Chelsea transfer news");

        assertThat(result.externalPostCreatedAt())
                .isEqualTo(EXTERNAL_POST_CREATED_AT);

        assertThat(result.contentCreatedAt())
                .isEqualTo(post.getContentCreatedAt());

        assertThat(result.transferRelated()).isTrue();

        verify(corePostRepository).findById(postId);
    }

    @Test
    @DisplayName("존재하지 않는 게시물을 조회하면 예외가 발생한다")
    void getPostNotFound() {
        // given
        Long postId = 999L;

        when(corePostRepository.findById(postId))
                .thenReturn(Optional.empty());

        // when & then
        assertThatThrownBy(() ->
                corePostQueryService.getPost(postId)
        ).isInstanceOf(NotFoundCorePostException.class);

        verify(corePostRepository).findById(postId);
    }

    // =========================================================
    // 목록 조회
    // =========================================================

    @Test
    @DisplayName("게시물 목록을 응답 DTO로 변환하여 반환한다")
    void getPosts() {
        // given
        PageRequest pageable = PageRequest.of(0, 20);

        CorePost post1 = createPost(
                1L,
                "Chelsea transfer news",
                "external-1",
                true
        );

        CorePost post2 = createPost(
                2L,
                "Liverpool match news",
                "external-2",
                false
        );

        Slice<CorePost> slice = new SliceImpl<>(
                List.of(post2, post1),
                pageable,
                false
        );

        when(corePostRepository.search(EMPTY_CONDITION, pageable))
                .thenReturn(slice);

        // when
        CorePostSliceResponse result =
                corePostQueryService.getPosts(EMPTY_CONDITION, 0);

        // then
        assertThat(result.corePosts()).hasSize(2);

        assertThat(result.corePosts())
                .extracting(CorePostResponse::postId)
                .containsExactly(2L, 1L);

        assertThat(result.corePosts())
                .extracting(CorePostResponse::content)
                .containsExactly(
                        "Liverpool match news",
                        "Chelsea transfer news"
                );

        assertThat(result.corePosts())
                .extracting(CorePostResponse::transferRelated)
                .containsExactly(false, true);

        assertThat(result.hasNext()).isFalse();
        assertThat(result.hasPrevious()).isFalse();

        verify(corePostRepository).search(EMPTY_CONDITION, pageable);
    }

    @Test
    @DisplayName("검색 결과가 없으면 빈 게시물 목록을 반환한다")
    void getPostsWithEmptyResult() {
        // given
        CorePostSearchCondition condition =
                new CorePostSearchCondition(
                        JOURNALIST,
                        true,
                        "Barcelona"
                );

        PageRequest pageable = PageRequest.of(0, 20);

        Slice<CorePost> slice = new SliceImpl<>(
                List.of(),
                pageable,
                false
        );

        when(corePostRepository.search(condition, pageable))
                .thenReturn(slice);

        // when
        CorePostSliceResponse result =
                corePostQueryService.getPosts(condition, 0);

        // then
        assertThat(result.corePosts()).isEmpty();
        assertThat(result.hasNext()).isFalse();
        assertThat(result.hasPrevious()).isFalse();

        verify(corePostRepository).search(condition, pageable);
    }

    // =========================================================
    // 페이지 정책
    // =========================================================

    @ParameterizedTest
    @ValueSource(ints = {0, 1, 5})
    @DisplayName("검색 조건과 요청 페이지 및 고정 페이지 크기 20을 Repository에 전달한다")
    void getPostsWithPagination(int page) {
        // given
        CorePostSearchCondition condition =
                new CorePostSearchCondition(
                        JOURNALIST,
                        true,
                        "Chelsea"
                );

        PageRequest pageable = PageRequest.of(page, 20);

        Slice<CorePost> slice = new SliceImpl<>(
                List.of(),
                pageable,
                false
        );

        when(corePostRepository.search(condition, pageable))
                .thenReturn(slice);

        // when
        CorePostSliceResponse result =
                corePostQueryService.getPosts(condition, page);

        // then
        assertThat(result.corePosts()).isEmpty();
        assertThat(result.hasNext()).isFalse();

        assertThat(result.hasPrevious())
                .isEqualTo(page > 0);

        verify(corePostRepository).search(condition, pageable);
    }

    // =========================================================
    // Slice 페이징 정보
    // =========================================================

    @ParameterizedTest
    @CsvSource({
            "0, true, false",
            "0, false, false",
            "1, true, true",
            "1, false, true"
    })
    @DisplayName("Slice의 다음 및 이전 페이지 정보를 응답 DTO에 유지한다")
    void getPostsWithNavigation(
            int page,
            boolean hasNext,
            boolean expectedHasPrevious
    ) {
        // given
        PageRequest pageable = PageRequest.of(page, 20);

        List<CorePost> posts = IntStream.rangeClosed(1, 20)
                .mapToObj(i -> createPost(
                        (long) i,
                        "content-" + i,
                        "external-" + i,
                        true
                ))
                .toList();

        Slice<CorePost> slice = new SliceImpl<>(
                posts,
                pageable,
                hasNext
        );

        when(corePostRepository.search(EMPTY_CONDITION, pageable))
                .thenReturn(slice);

        // when
        CorePostSliceResponse result =
                corePostQueryService.getPosts(EMPTY_CONDITION, page);

        // then
        assertThat(result.corePosts()).hasSize(20);

        assertThat(result.hasNext())
                .isEqualTo(hasNext);

        assertThat(result.hasPrevious())
                .isEqualTo(expectedHasPrevious);

        verify(corePostRepository).search(EMPTY_CONDITION, pageable);
    }

    // =========================================================
    // Test Fixture
    // =========================================================

    private CorePost createPost(
            Long postId,
            String content,
            String externalPostId,
            boolean transferRelated
    ) {
        CorePost post = CorePost.createPost(
                JOURNALIST,
                content,
                externalPostId,
                EXTERNAL_POST_CREATED_AT,
                transferRelated
        );

        ReflectionTestUtils.setField(post, "id", postId);

        return post;
    }
}