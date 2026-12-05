package com.dhoon.transfertracker.internal.core.sync.service;

import com.dhoon.transfertracker.external.openai.client.OpenAiClient;
import com.dhoon.transfertracker.external.openai.dto.request.CorePostGenerationRequest;
import com.dhoon.transfertracker.external.openai.dto.response.CorePostGenerationResponse;
import com.dhoon.transfertracker.external.openai.exception.InvalidGenerationPostResponseException;
import com.dhoon.transfertracker.internal.core.sync.dto.response.CollectedPost;
import com.dhoon.transfertracker.internal.core.sync.dto.response.GeneratedCorePost;
import com.dhoon.transfertracker.internal.post.domain.PostJournalist;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CorePostGenerationServiceTest {

    @Mock
    private OpenAiClient openAiClient;

    @InjectMocks
    private CorePostGenerationService generationService;

    private static final PostJournalist JOURNALIST =
            PostJournalist.FABRIZIO_ROMANO;

    private static final Instant CREATED_AT =
            Instant.parse("2025-01-01T10:00:00Z");



    @Test
    @DisplayName("가공된 게시물을 GeneratedCorePost로 변환한다")
    void generationPosts() {

        // given
        CollectedPost collectedPost = createCollectedPost("100");

        CorePostGenerationResponse.Post generatedPost =
                createGeneratedPost(
                        "100",
                        "첼시가 선수 영입을 추진하고 있다.",
                        true
                );

        when(openAiClient.generateCorePost(
                any(CorePostGenerationRequest.class)
        )).thenReturn(createResponse(generatedPost));

        // when
        List<GeneratedCorePost> result =
                generationService.generationPosts(
                        List.of(collectedPost)
                );

        // then
        assertThat(result).hasSize(1);

        GeneratedCorePost post = result.getFirst();

        assertThat(post.journalist()).isEqualTo(JOURNALIST);

        assertThat(post.externalPostId()).isEqualTo("100");

        assertThat(post.content())
                .isEqualTo("첼시가 선수 영입을 추진하고 있다.");

        assertThat(post.externalPostCreatedAt())
                .isEqualTo(CREATED_AT);

        assertThat(post.transferRelated()).isTrue();
    }


    @Test
    @DisplayName("수집된 게시물을 OpenAI 요청 DTO로 정상 변환한다")
    void convertToGenerationRequest() {

        // given
        CollectedPost collectedPost =
                createCollectedPost("100");

        when(openAiClient.generateCorePost(
                any(CorePostGenerationRequest.class)
        )).thenReturn(createResponse(
                createGeneratedPost("100", "가공된 소식", true)
        ));

        ArgumentCaptor<CorePostGenerationRequest> captor =
                ArgumentCaptor.forClass(
                        CorePostGenerationRequest.class
                );

        // when
        generationService.generationPosts(
                List.of(collectedPost)
        );

        // then
        verify(openAiClient).generateCorePost(captor.capture());

        CorePostGenerationRequest request = captor.getValue();

        assertThat(request.posts()).hasSize(1);

        CorePostGenerationRequest.Post post =
                request.posts().getFirst();

        assertThat(post.externalPostId())
                .isEqualTo(collectedPost.externalPostId());

        assertThat(post.journalistName())
                .isEqualTo(JOURNALIST.getDisplayerName());

        assertThat(post.content())
                .isEqualTo(collectedPost.content());
    }


    @Test
    @DisplayName("뉴스 가치가 없는 게시물은 최종 결과에서 제외한다")
    void excludeNotNewsworthyPosts() {

        // given
        List<CollectedPost> collectedPosts = List.of(
                createCollectedPost("100"),
                createCollectedPost("200"),
                createCollectedPost("300")
        );

        when(openAiClient.generateCorePost(
                any(CorePostGenerationRequest.class)
        )).thenReturn(createResponse(
                createGeneratedPost("100", "첼시 소식", true),
                createNotNewsworthyPost("200"),
                createGeneratedPost("300", "리버풀 소식", false)
        ));

        // when
        List<GeneratedCorePost> result =
                generationService.generationPosts(collectedPosts);

        // then
        assertThat(result)
                .extracting(GeneratedCorePost::externalPostId)
                .containsExactlyInAnyOrder("100", "300");
    }


    @Test
    @DisplayName("모든 게시물이 뉴스 가치가 없으면 빈 리스트를 반환한다")
    void generationPostsWithAllNotNewsworthyPosts() {

        // given
        List<CollectedPost> collectedPosts = List.of(
                createCollectedPost("100"),
                createCollectedPost("200")
        );

        when(openAiClient.generateCorePost(
                any(CorePostGenerationRequest.class)
        )).thenReturn(createResponse(
                createNotNewsworthyPost("100"),
                createNotNewsworthyPost("200")
        ));

        // when
        List<GeneratedCorePost> result =
                generationService.generationPosts(collectedPosts);

        // then
        assertThat(result).isNotNull().isEmpty();
    }


    @Test
    @DisplayName("이적과 관련 없는 축구 뉴스도 정상적으로 반환한다")
    void generationNonTransferNews() {

        // given
        CollectedPost collectedPost =
                createCollectedPost("100");

        when(openAiClient.generateCorePost(
                any(CorePostGenerationRequest.class)
        )).thenReturn(createResponse(
                createGeneratedPost(
                        "100",
                        "첼시의 주전 선수가 부상을 당했다.",
                        false
                )
        ));

        // when
        List<GeneratedCorePost> result =
                generationService.generationPosts(
                        List.of(collectedPost)
                );

        // then
        assertThat(result).hasSize(1);

        assertThat(result.getFirst().transferRelated())
                .isFalse();

        assertThat(result.getFirst().content())
                .isEqualTo("첼시의 주전 선수가 부상을 당했다.");
    }


    @Test
    @DisplayName("가공 결과의 순서가 달라도 외부 게시물 ID를 기준으로 매칭한다")
    void matchPostsByExternalPostId() {

        // given
        Instant firstCreatedAt =
                Instant.parse("2025-01-01T10:00:00Z");

        Instant secondCreatedAt =
                Instant.parse("2025-01-02T10:00:00Z");

        Instant thirdCreatedAt =
                Instant.parse("2025-01-03T10:00:00Z");

        List<CollectedPost> collectedPosts = List.of(
                new CollectedPost(
                        JOURNALIST,
                        "100",
                        "Chelsea news",
                        firstCreatedAt
                ),
                new CollectedPost(
                        JOURNALIST,
                        "200",
                        "Liverpool news",
                        secondCreatedAt
                ),
                new CollectedPost(
                        JOURNALIST,
                        "300",
                        "Arsenal news",
                        thirdCreatedAt
                )
        );

        // 응답 순서: 300, 100, 200
        when(openAiClient.generateCorePost(
                any(CorePostGenerationRequest.class)
        )).thenReturn(createResponse(
                createGeneratedPost("300", "아스널 소식", false),
                createGeneratedPost("100", "첼시 소식", true),
                createGeneratedPost("200", "리버풀 소식", true)
        ));

        // when
        List<GeneratedCorePost> result =
                generationService.generationPosts(collectedPosts);

        // then
        assertThat(result)
                .extracting(
                        GeneratedCorePost::externalPostId,
                        GeneratedCorePost::content,
                        GeneratedCorePost::externalPostCreatedAt,
                        GeneratedCorePost::transferRelated
                )
                .containsExactlyInAnyOrder(
                        tuple("100", "첼시 소식", firstCreatedAt, true),
                        tuple("200", "리버풀 소식", secondCreatedAt, true),
                        tuple("300", "아스널 소식", thirdCreatedAt, false)
                );
    }


    @Test
    @DisplayName("일부 게시물의 가공 결과가 누락되어도 정상 결과만 반환한다")
    void generationPostsWithPartialResponse() {

        // given
        List<CollectedPost> collectedPosts = List.of(
                createCollectedPost("100"),
                createCollectedPost("200"),
                createCollectedPost("300")
        );

        when(openAiClient.generateCorePost(
                any(CorePostGenerationRequest.class)
        )).thenReturn(createResponse(
                createGeneratedPost("100", "첼시 소식", true),
                createGeneratedPost("300", "아스널 소식", false)
        ));

        // when
        List<GeneratedCorePost> result =
                generationService.generationPosts(collectedPosts);

        // then
        assertThat(result)
                .extracting(GeneratedCorePost::externalPostId)
                .containsExactlyInAnyOrder("100", "300");
    }


    @Test
    @DisplayName("여러 게시물을 하나의 OpenAI 배치 요청으로 전달한다")
    void generatePostsWithSingleBatchRequest() {

        // given
        List<CollectedPost> collectedPosts = List.of(
                createCollectedPost("100"),
                createCollectedPost("200"),
                createCollectedPost("300")
        );

        when(openAiClient.generateCorePost(
                any(CorePostGenerationRequest.class)
        )).thenReturn(createResponse(
                createGeneratedPost("100", "첼시 소식", true),
                createGeneratedPost("200", "리버풀 소식", true),
                createGeneratedPost("300", "아스널 소식", false)
        ));

        ArgumentCaptor<CorePostGenerationRequest> captor =
                ArgumentCaptor.forClass(
                        CorePostGenerationRequest.class
                );

        // when
        List<GeneratedCorePost> result =
                generationService.generationPosts(collectedPosts);

        // then
        assertThat(result).hasSize(3);

        verify(openAiClient, times(1))
                .generateCorePost(captor.capture());

        assertThat(captor.getValue().posts())
                .extracting(
                        CorePostGenerationRequest.Post::externalPostId
                )
                .containsExactlyInAnyOrder("100", "200", "300");

        verifyNoMoreInteractions(openAiClient);
    }


    @Test
    @DisplayName("OpenAiClient 호출이 실패하면 예외를 전파한다")
    void generationPostsWithOpenAiFailure() {

        // given
        List<CollectedPost> collectedPosts =
                List.of(createCollectedPost("100"));

        InvalidGenerationPostResponseException exception =
                new InvalidGenerationPostResponseException();

        when(openAiClient.generateCorePost(
                any(CorePostGenerationRequest.class)
        )).thenThrow(exception);

        // when & then
        assertThatThrownBy(() ->
                generationService.generationPosts(collectedPosts)
        ).isSameAs(exception);
    }


    // ==================================================
    // Test Fixture
    // ==================================================

    private CollectedPost createCollectedPost(String externalPostId) {

        return new CollectedPost(
                JOURNALIST,
                externalPostId,
                "original-content-" + externalPostId,
                CREATED_AT
        );
    }


    private CorePostGenerationResponse.Post createGeneratedPost(
            String externalPostId,
            String content,
            boolean transferRelated
    ) {

        return new CorePostGenerationResponse.Post(
                externalPostId,
                true,
                transferRelated,
                content
        );
    }


    private CorePostGenerationResponse.Post createNotNewsworthyPost(
            String externalPostId
    ) {

        return new CorePostGenerationResponse.Post(
                externalPostId,
                false,
                false,
                null
        );
    }


    private CorePostGenerationResponse createResponse(
            CorePostGenerationResponse.Post... posts
    ) {

        return new CorePostGenerationResponse(List.of(posts));
    }
}