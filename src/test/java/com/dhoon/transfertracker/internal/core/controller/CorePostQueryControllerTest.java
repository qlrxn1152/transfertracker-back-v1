package com.dhoon.transfertracker.internal.core.controller;

import com.dhoon.transfertracker.internal.core.domain.CorePost;
import com.dhoon.transfertracker.internal.core.exception.NotFoundCorePostException;
import com.dhoon.transfertracker.internal.core.query.controller.CorePostQueryController;
import com.dhoon.transfertracker.internal.core.query.dto.request.CorePostSearchCondition;
import com.dhoon.transfertracker.internal.core.query.dto.response.CorePostResponse;
import com.dhoon.transfertracker.internal.core.query.dto.response.CorePostSliceResponse;
import com.dhoon.transfertracker.internal.core.query.service.CorePostQueryService;
import com.dhoon.transfertracker.internal.member.repository.MemberRepository;
import com.dhoon.transfertracker.internal.post.domain.PostJournalist;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.List;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(CorePostQueryController.class)
@AutoConfigureMockMvc(addFilters = false)
class CorePostQueryControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private MemberRepository memberRepository;


    @MockitoBean
    private CorePostQueryService corePostQueryService;

    private static final String BASE_URL = "/api/core/posts";

    private static final PostJournalist JOURNALIST =
            PostJournalist.FABRIZIO_ROMANO;

    private static final Instant EXTERNAL_POST_CREATED_AT =
            Instant.parse("2025-01-01T10:00:00Z");

    private static final Instant CONTENT_CREATED_AT =
            Instant.parse("2025-01-01T11:00:00Z");

    private static final CorePostSearchCondition EMPTY_CONDITION =
            new CorePostSearchCondition(null, null, null);

    // =========================================================
    // 단건 조회4
    // =========================================================

    @Test
    @DisplayName("게시물 단건 조회에 성공하면 200 OK를 반환한다")
    void getPost() throws Exception {
        // given
        Long postId = 1L;

        CorePostResponse response = createResponse(
                postId,
                "Chelsea transfer news",
                true
        );

        when(corePostQueryService.getPost(postId))
                .thenReturn(response);

        // when & then
        mockMvc.perform(get(BASE_URL + "/{postId}", postId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.postId").value(1))
                .andExpect(jsonPath("$.journalist")
                        .value("FABRIZIO_ROMANO"))
                .andExpect(jsonPath("$.content")
                        .value("Chelsea transfer news"))
                .andExpect(jsonPath("$.externalPostCreatedAt")
                        .value(EXTERNAL_POST_CREATED_AT.toString()))
                .andExpect(jsonPath("$.contentCreatedAt")
                        .value(CONTENT_CREATED_AT.toString()))
                .andExpect(jsonPath("$.transferRelated")
                        .value(true));

        verify(corePostQueryService).getPost(postId);
    }

    @Test
    @DisplayName("존재하지 않는 게시물을 조회하면 404 Not Found를 반환한다")
    void getPostNotFound() throws Exception {
        // given
        Long postId = 999L;

        when(corePostQueryService.getPost(postId))
                .thenThrow(new NotFoundCorePostException());

        // when & then
        mockMvc.perform(get(BASE_URL + "/{postId}", postId))
                .andExpect(status().isNotFound());

        verify(corePostQueryService).getPost(postId);
    }

    @ParameterizedTest
    @ValueSource(longs = {0L, -1L, -100L})
    @DisplayName("게시물 ID가 0 이하이면 400 Bad Request를 반환한다")
    void getPostWithInvalidId(long postId) throws Exception {
        // when & then
        mockMvc.perform(get(BASE_URL + "/{postId}", postId))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(corePostQueryService);
    }

    @Test
    @DisplayName("게시물 ID가 숫자가 아니면 400 Bad Request를 반환한다")
    void getPostWithInvalidIdType() throws Exception {
        // when & then
        mockMvc.perform(get(BASE_URL + "/invalid"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(corePostQueryService);
    }

    // =========================================================
    // 전체 목록 조회
    // =========================================================

    @Test
    @DisplayName("검색 조건이 없으면 기본 조건과 첫 번째 페이지로 조회한다")
    void getPosts() throws Exception {
        // given
        CorePostResponse post1 = createResponse(
                1L, "Chelsea transfer news", true
        );

        CorePostResponse post2 = createResponse(
                2L, "Liverpool match news", false
        );

        CorePostSliceResponse response =
                new CorePostSliceResponse(
                        List.of(post2, post1),
                        false,
                        false
                );

        when(corePostQueryService.getPosts(EMPTY_CONDITION, 0))
                .thenReturn(response);

        // when & then
        mockMvc.perform(get(BASE_URL))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.corePosts.length()").value(2))
                .andExpect(jsonPath("$.corePosts[0].postId").value(2))
                .andExpect(jsonPath("$.corePosts[1].postId").value(1))
                .andExpect(jsonPath("$.hasNext").value(false))
                .andExpect(jsonPath("$.hasPrevious").value(false));

        verify(corePostQueryService)
                .getPosts(EMPTY_CONDITION, 0);
    }

    @Test
    @DisplayName("조회 결과가 없으면 빈 게시물 목록을 반환한다")
    void getPostsWithEmptyResult() throws Exception {
        // given
        CorePostSliceResponse response =
                new CorePostSliceResponse(
                        List.of(),
                        false,
                        false
                );

        when(corePostQueryService.getPosts(EMPTY_CONDITION, 0))
                .thenReturn(response);

        // when & then
        mockMvc.perform(get(BASE_URL))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.corePosts").isEmpty())
                .andExpect(jsonPath("$.hasNext").value(false))
                .andExpect(jsonPath("$.hasPrevious").value(false));

        verify(corePostQueryService)
                .getPosts(EMPTY_CONDITION, 0);
    }

    // =========================================================
    // 검색 조건 바인딩
    // =========================================================

    @Test
    @DisplayName("기자 검색 조건을 DTO에 바인딩한다")
    void getPostsByJournalist() throws Exception {
        // given
        CorePostSearchCondition condition =
                new CorePostSearchCondition(
                        JOURNALIST, null, null
                );

        when(corePostQueryService.getPosts(condition, 0))
                .thenReturn(emptyResponse());

        // when & then
        mockMvc.perform(
                        get(BASE_URL)
                                .param("journalist", JOURNALIST.name())
                )
                .andExpect(status().isOk());

        verify(corePostQueryService).getPosts(condition, 0);
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    @DisplayName("이적 여부 검색 조건을 DTO에 바인딩한다")
    void getPostsByTransferRelated(
            boolean transferRelated
    ) throws Exception {
        // given
        CorePostSearchCondition condition =
                new CorePostSearchCondition(
                        null, transferRelated, null
                );

        when(corePostQueryService.getPosts(condition, 0))
                .thenReturn(emptyResponse());

        // when & then
        mockMvc.perform(
                        get(BASE_URL)
                                .param(
                                        "transferRelated",
                                        String.valueOf(transferRelated)
                                )
                )
                .andExpect(status().isOk());

        verify(corePostQueryService).getPosts(condition, 0);
    }

    @Test
    @DisplayName("검색어를 DTO에 바인딩한다")
    void getPostsByKeyword() throws Exception {
        // given
        String keyword = "Chelsea";

        CorePostSearchCondition condition =
                new CorePostSearchCondition(
                        null, null, keyword
                );

        when(corePostQueryService.getPosts(condition, 0))
                .thenReturn(emptyResponse());

        // when & then
        mockMvc.perform(
                        get(BASE_URL)
                                .param("keyword", keyword)
                )
                .andExpect(status().isOk());

        verify(corePostQueryService).getPosts(condition, 0);
    }

    @Test
    @DisplayName("모든 검색 조건과 페이지 번호를 바인딩한다")
    void getPostsWithAllConditions() throws Exception {
        // given
        CorePostSearchCondition condition =
                new CorePostSearchCondition(
                        JOURNALIST,
                        true,
                        "Chelsea"
                );

        when(corePostQueryService.getPosts(condition, 2))
                .thenReturn(
                        new CorePostSliceResponse(
                                List.of(),
                                false,
                                true
                        )
                );

        // when & then
        mockMvc.perform(
                        get(BASE_URL)
                                .param("journalist", JOURNALIST.name())
                                .param("transferRelated", "true")
                                .param("keyword", "Chelsea")
                                .param("page", "2")
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.hasNext").value(false))
                .andExpect(jsonPath("$.hasPrevious").value(true));

        verify(corePostQueryService).getPosts(condition, 2);
    }

    // =========================================================
    // 페이징
    // =========================================================

    @ParameterizedTest
    @ValueSource(ints = {0, 1, 5})
    @DisplayName("요청받은 페이지 번호를 Service에 전달한다")
    void getPostsWithPage(int page) throws Exception {
        // given
        when(corePostQueryService.getPosts(EMPTY_CONDITION, page))
                .thenReturn(
                        new CorePostSliceResponse(
                                List.of(),
                                false,
                                page > 0
                        )
                );

        // when & then
        mockMvc.perform(
                        get(BASE_URL)
                                .param("page", String.valueOf(page))
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.hasPrevious")
                        .value(page > 0));

        verify(corePostQueryService)
                .getPosts(EMPTY_CONDITION, page);
    }

    @Test
    @DisplayName("다음 페이지가 존재하면 hasNext true를 반환한다")
    void getPostsWithNextPage() throws Exception {
        // given
        List<CorePostResponse> posts =
                java.util.stream.IntStream.rangeClosed(1, 20)
                        .mapToObj(i -> createResponse(
                                (long) i,
                                "content-" + i,
                                true
                        ))
                        .toList();

        CorePostSliceResponse response =
                new CorePostSliceResponse(
                        posts,
                        true,
                        false
                );

        when(corePostQueryService.getPosts(EMPTY_CONDITION, 0))
                .thenReturn(response);

        // when & then
        mockMvc.perform(get(BASE_URL))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.corePosts.length()").value(20))
                .andExpect(jsonPath("$.hasNext").value(true))
                .andExpect(jsonPath("$.hasPrevious").value(false));

        verify(corePostQueryService)
                .getPosts(EMPTY_CONDITION, 0);
    }

    // =========================================================
    // 잘못된 요청
    // =========================================================

    @ParameterizedTest
    @ValueSource(ints = {-1, -10})
    @DisplayName("페이지 번호가 음수이면 400 Bad Request를 반환한다")
    void getPostsWithInvalidPage(int page) throws Exception {
        // when & then
        mockMvc.perform(
                        get(BASE_URL)
                                .param("page", String.valueOf(page))
                )
                .andExpect(status().isBadRequest());

        verifyNoInteractions(corePostQueryService);
    }

    @Test
    @DisplayName("페이지 번호가 숫자가 아니면 400 Bad Request를 반환한다")
    void getPostsWithInvalidPageType() throws Exception {
        // when & then
        mockMvc.perform(
                        get(BASE_URL)
                                .param("page", "invalid")
                )
                .andExpect(status().isBadRequest());

        verifyNoInteractions(corePostQueryService);
    }

    @Test
    @DisplayName("존재하지 않는 기자 Enum을 전달하면 400 Bad Request를 반환한다")
    void getPostsWithInvalidJournalist() throws Exception {
        // when & then
        mockMvc.perform(
                        get(BASE_URL)
                                .param("journalist", "INVALID_JOURNALIST")
                )
                .andExpect(status().isBadRequest());

        verifyNoInteractions(corePostQueryService);
    }

    @Test
    @DisplayName("이적 여부의 타입이 올바르지 않으면 400 Bad Request를 반환한다")
    void getPostsWithInvalidTransferRelated() throws Exception {
        // when & then
        mockMvc.perform(
                        get(BASE_URL)
                                .param("transferRelated", "invalid")
                )
                .andExpect(status().isBadRequest());

        verifyNoInteractions(corePostQueryService);
    }

    // =========================================================
    // Test Fixture
    // =========================================================

    private CorePostResponse createResponse(
            Long postId,
            String content,
            boolean transferRelated
    ) {
        CorePost post = CorePost.createPost(
                JOURNALIST,
                content,
                "external-" + postId,
                EXTERNAL_POST_CREATED_AT,
                transferRelated
        );

        ReflectionTestUtils.setField(post, "id", postId);

        ReflectionTestUtils.setField(
                post,
                "contentCreatedAt",
                CONTENT_CREATED_AT
        );

        return CorePostResponse.create(post);
    }

    private CorePostSliceResponse emptyResponse() {
        return new CorePostSliceResponse(
                List.of(),
                false,
                false
        );
    }
}