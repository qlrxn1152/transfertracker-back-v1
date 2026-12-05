package com.dhoon.transfertracker.internal.core.sync.service;

import com.dhoon.transfertracker.external.x.client.XClient;
import com.dhoon.transfertracker.external.x.dto.response.XPostsResponse;
import com.dhoon.transfertracker.external.x.exception.InvalidXUserPostResponseException;
import com.dhoon.transfertracker.internal.core.exception.InvalidJournalistException;
import com.dhoon.transfertracker.internal.core.repository.CorePostRepository;
import com.dhoon.transfertracker.internal.core.sync.dto.response.CollectedPost;
import com.dhoon.transfertracker.internal.post.domain.PostJournalist;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataAccessResourceFailureException;

import java.time.Instant;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CorePostCollectionServiceTest {

    @Mock
    private XClient xClient;

    @Mock
    private CorePostRepository corePostRepository;

    @InjectMocks
    private CorePostCollectionService collectionService;

    private static final PostJournalist JOURNALIST =
            PostJournalist.FABRIZIO_ROMANO;

    private static final String CREATED_AT =
            "2025-01-01T10:00:00Z";


    @Test
    @DisplayName("기자가 null이면 예외가 발생한다")
    void collectPostsWithNullJournalist() {
        // when & then
        assertThatThrownBy(() ->
                collectionService.collectPosts(null)
        ).isInstanceOf(InvalidJournalistException.class);

        verifyNoInteractions(xClient, corePostRepository);
    }


    @Test
    @DisplayName("외부에서 수집된 게시물이 없으면 빈 리스트를 반환한다")
    void collectPostsWithEmptyPosts() {
        // given
        when(xClient.fetchJournalistPosts(JOURNALIST))
                .thenReturn(createResponse(List.of()));

        // when
        List<CollectedPost> result =
                collectionService.collectPosts(JOURNALIST);

        // then
        assertThat(result).isEmpty();

        verify(xClient).fetchJournalistPosts(JOURNALIST);
        verifyNoInteractions(corePostRepository);
    }


    @Test
    @DisplayName("모든 게시물이 이미 DB에 존재하면 빈 리스트를 반환한다")
    void collectPostsWithAllExistingPosts() {
        // given
        List<XPostsResponse.Post> posts = List.of(
                createPost("100"),
                createPost("200"),
                createPost("300")
        );

        List<String> externalPostIds =
                List.of("100", "200", "300");

        when(xClient.fetchJournalistPosts(JOURNALIST))
                .thenReturn(createResponse(posts));

        when(corePostRepository.findExistingExternalPostIds(externalPostIds))
                .thenReturn(Set.of("100", "200", "300"));

        // when
        List<CollectedPost> result =
                collectionService.collectPosts(JOURNALIST);

        // then
        assertThat(result).isEmpty();

        verify(xClient).fetchJournalistPosts(JOURNALIST);

        verify(corePostRepository)
                .findExistingExternalPostIds(externalPostIds);
    }


    @Test
    @DisplayName("일부 게시물이 DB에 존재하면 신규 게시물만 반환한다")
    void collectPostsWithPartialExistingPosts() {
        // given
        List<XPostsResponse.Post> posts = List.of(
                createPost("100"),
                createPost("200"),
                createPost("300")
        );

        List<String> externalPostIds =
                List.of("100", "200", "300");

        when(xClient.fetchJournalistPosts(JOURNALIST))
                .thenReturn(createResponse(posts));

        when(corePostRepository.findExistingExternalPostIds(externalPostIds))
                .thenReturn(Set.of("100", "300"));

        // when
        List<CollectedPost> result =
                collectionService.collectPosts(JOURNALIST);

        // then
        assertThat(result)
                .extracting(CollectedPost::externalPostId)
                .containsExactly("200");

        verify(corePostRepository)
                .findExistingExternalPostIds(externalPostIds);
    }


    @Test
    @DisplayName("모든 게시물이 신규 게시물이면 전체 게시물을 반환한다")
    void collectPostsWithAllNewPosts() {
        // given
        List<XPostsResponse.Post> posts = List.of(
                createPost("100"),
                createPost("200"),
                createPost("300")
        );

        List<String> externalPostIds =
                List.of("100", "200", "300");

        when(xClient.fetchJournalistPosts(JOURNALIST))
                .thenReturn(createResponse(posts));

        when(corePostRepository.findExistingExternalPostIds(externalPostIds))
                .thenReturn(Set.of());

        // when
        List<CollectedPost> result =
                collectionService.collectPosts(JOURNALIST);

        // then
        assertThat(result)
                .extracting(CollectedPost::externalPostId)
                .containsExactlyInAnyOrder("100", "200", "300");
    }


    @Test
    @DisplayName("신규 게시물을 CollectedPost로 정상 변환한다")
    void convertToCollectedPost() {
        // given
        XPostsResponse.Post post = new XPostsResponse.Post(
                "100",
                "Chelsea transfer news",
                CREATED_AT
        );

        when(xClient.fetchJournalistPosts(JOURNALIST))
                .thenReturn(createResponse(List.of(post)));

        when(corePostRepository.findExistingExternalPostIds(List.of("100")))
                .thenReturn(Set.of());

        // when
        List<CollectedPost> result =
                collectionService.collectPosts(JOURNALIST);

        // then
        assertThat(result).hasSize(1);

        CollectedPost collectedPost = result.getFirst();

        assertThat(collectedPost.journalist())
                .isEqualTo(JOURNALIST);

        assertThat(collectedPost.externalPostId())
                .isEqualTo("100");

        assertThat(collectedPost.content())
                .isEqualTo("Chelsea transfer news");

        assertThat(collectedPost.externalPostCreatedAt())
                .isEqualTo(Instant.parse(CREATED_AT));
    }


    @Test
    @DisplayName("여러 게시물의 기존 ID 조회를 한 번만 수행한다")
    void findExistingExternalPostIdsOnce() {
        // given
        List<XPostsResponse.Post> posts = List.of(
                createPost("100"),
                createPost("200"),
                createPost("300"),
                createPost("400"),
                createPost("500")
        );

        List<String> externalPostIds =
                List.of("100", "200", "300", "400", "500");

        when(xClient.fetchJournalistPosts(JOURNALIST))
                .thenReturn(createResponse(posts));

        when(corePostRepository.findExistingExternalPostIds(externalPostIds))
                .thenReturn(Set.of("100", "300"));

        // when
        List<CollectedPost> result =
                collectionService.collectPosts(JOURNALIST);

        // then
        assertThat(result)
                .extracting(CollectedPost::externalPostId)
                .containsExactlyInAnyOrder("200", "400", "500");

        verify(corePostRepository, times(1))
                .findExistingExternalPostIds(externalPostIds);

        verifyNoMoreInteractions(corePostRepository);
    }


    @Test
    @DisplayName("XClient 호출이 실패하면 예외를 전파한다")
    void collectPostsWithXClientFailure() {
        // given
        InvalidXUserPostResponseException exception =
                new InvalidXUserPostResponseException();

        when(xClient.fetchJournalistPosts(JOURNALIST))
                .thenThrow(exception);

        // when & then
        assertThatThrownBy(() ->
                collectionService.collectPosts(JOURNALIST)
        ).isSameAs(exception);

        verifyNoInteractions(corePostRepository);
    }


    @Test
    @DisplayName("DB 기존 게시물 조회에 실패하면 예외를 전파한다")
    void collectPostsWithRepositoryFailure() {
        // given
        List<XPostsResponse.Post> posts =
                List.of(createPost("100"));

        DataAccessResourceFailureException exception =
                new DataAccessResourceFailureException("DB 조회 실패");

        when(xClient.fetchJournalistPosts(JOURNALIST))
                .thenReturn(createResponse(posts));

        when(corePostRepository.findExistingExternalPostIds(List.of("100")))
                .thenThrow(exception);

        // when & then
        assertThatThrownBy(() ->
                collectionService.collectPosts(JOURNALIST)
        ).isSameAs(exception);
    }


    // ==================================================
    // Test Fixture
    // ==================================================

    private XPostsResponse.Post createPost(String externalPostId) {
        return new XPostsResponse.Post(
                externalPostId,
                "content-" + externalPostId,
                CREATED_AT
        );
    }

    private XPostsResponse createResponse(
            List<XPostsResponse.Post> posts
    ) {
        return new XPostsResponse(
                posts,
                new XPostsResponse.Meta(
                        posts.size(),
                        null,
                        null,
                        null,
                        null
                ),
                List.of()
        );
    }
}