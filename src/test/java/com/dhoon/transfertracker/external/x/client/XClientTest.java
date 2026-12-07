package com.dhoon.transfertracker.external.x.client;

import com.dhoon.transfertracker.external.x.dto.response.XPostsResponse;
import com.dhoon.transfertracker.external.x.exception.InvalidXUserPostResponseException;
import com.dhoon.transfertracker.internal.post.domain.PostJournalist;
import com.dhoon.transfertracker.etc.monitoring.ExternalApiMetrics;
import com.github.tomakehurst.wiremock.junit5.WireMockExtension;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import static com.github.tomakehurst.wiremock.client.WireMock.*;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

class XClientTest {

    @RegisterExtension
    static WireMockExtension wireMock =
            WireMockExtension.newInstance()
                    .options(wireMockConfig().dynamicPort())
                    .build();

    private XClient xClient;

    private static final PostJournalist JOURNALIST =
            PostJournalist.FABRIZIO_ROMANO;

    private static final String USER_ID =
            JOURNALIST.getXUserId();

    private static final String REQUEST_PATH =
            "/2/users/" + USER_ID + "/tweets";

    private static final String CREATED_AT =
            "2025-01-01T10:00:00Z";

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {

        RestClient restClient = RestClient.builder()
                .baseUrl(wireMock.baseUrl())
                .build();

        ObjectProvider<ExternalApiMetrics> metricsProvider =
                mock(ObjectProvider.class);

        xClient = new XClient(restClient, metricsProvider);
    }

    // =========================================================
    // HTTP 요청
    // =========================================================

    @Test
    @DisplayName("기자 ID와 기본 조회 크기 15를 전달한다")
    void fetchJournalistPosts() {
        // given
        stubResponse("""
                {
                    "meta": {
                        "result_count": 0
                    }
                }
                """);

        // when
        xClient.fetchJournalistPosts(JOURNALIST);

        // then
        wireMock.verify(
                1,
                getRequestedFor(urlPathEqualTo(REQUEST_PATH))
                        .withQueryParam(
                                "max_results", equalTo("15")
                        )
                        .withQueryParam(
                                "tweet.fields", equalTo("created_at")
                        )
                        .withQueryParam(
                                "pagination_token", absent()
                        )
        );
    }

    @Test
    @DisplayName("페이지 토큰이 존재하면 요청 파라미터에 포함한다")
    void fetchUserPostsWithPaginationToken() {
        // given
        stubResponse("""
                {
                    "meta": {
                        "result_count": 0
                    }
                }
                """);

        // when
        xClient.fetchUserPosts(USER_ID, 10, "next-token");

        // then
        wireMock.verify(
                1,
                getRequestedFor(urlPathEqualTo(REQUEST_PATH))
                        .withQueryParam(
                                "max_results", equalTo("10")
                        )
                        .withQueryParam(
                                "tweet.fields", equalTo("created_at")
                        )
                        .withQueryParam(
                                "pagination_token",
                                equalTo("next-token")
                        )
        );
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "   ", "\t"})
    @DisplayName("페이지 토큰이 null 또는 공백이면 요청에서 제외한다")
    void fetchUserPostsWithoutPaginationToken(String token) {
        // given
        stubResponse("""
                {
                    "meta": {
                        "result_count": 0
                    }
                }
                """);

        // when
        xClient.fetchUserPosts(USER_ID, 10, token);

        // then
        wireMock.verify(
                1,
                getRequestedFor(urlPathEqualTo(REQUEST_PATH))
                        .withQueryParam(
                                "pagination_token", absent()
                        )
        );
    }

    // =========================================================
    // 정상 응답 및 역직렬화
    // =========================================================

    @Test
    @DisplayName("X API JSON 응답을 DTO로 역직렬화한다")
    void fetchUserPosts() {
        // given
        stubResponse("""
                {
                    "data": [
                        {
                            "id": "100",
                            "text": "Chelsea transfer news",
                            "created_at": "2025-01-01T10:00:00Z"
                        }
                    ],
                    "meta": {
                        "result_count": 1,
                        "newest_id": "100",
                        "oldest_id": "100",
                        "next_token": "next-token"
                    }
                }
                """);

        // when
        XPostsResponse result =
                xClient.fetchUserPosts(USER_ID, 10, null);

        // then
        assertThat(result).isNotNull();
        assertThat(result.data()).hasSize(1);

        XPostsResponse.Post post = result.data().getFirst();

        assertThat(post.id()).isEqualTo("100");
        assertThat(post.text()).isEqualTo("Chelsea transfer news");
        assertThat(post.createdAt()).isEqualTo(CREATED_AT);

        assertThat(result.meta().resultCount()).isEqualTo(1);
        assertThat(result.meta().newestId()).isEqualTo("100");
        assertThat(result.meta().oldestId()).isEqualTo("100");
        assertThat(result.meta().nextToken()).isEqualTo("next-token");
    }

    @Test
    @DisplayName("정의되지 않은 JSON 필드는 무시한다")
    void fetchUserPostsWithUnknownFields() {
        // given
        stubResponse("""
                {
                    "data": [
                        {
                            "id": "100",
                            "text": "Chelsea news",
                            "created_at": "2025-01-01T10:00:00Z",
                            "unknown_field": "unknown"
                        }
                    ],
                    "meta": {
                        "result_count": 1,
                        "unknown_meta": true
                    },
                    "unknown_response": {}
                }
                """);

        // when
        XPostsResponse result =
                xClient.fetchUserPosts(USER_ID, 10, null);

        // then
        assertThat(result.data()).hasSize(1);
        assertThat(result.data().getFirst().id()).isEqualTo("100");
    }

    @Test
    @DisplayName("정상 게시물이 여러 개 존재하면 모두 반환한다")
    void fetchMultiplePosts() {
        // given
        stubResponse(createResponse(
                """
                {
                    "id": "100",
                    "text": "Chelsea news",
                    "created_at": "2025-01-01T10:00:00Z"
                },
                {
                    "id": "200",
                    "text": "Liverpool news",
                    "created_at": "2025-01-01T11:00:00Z"
                }
                """,
                2
        ));

        // when
        XPostsResponse result =
                xClient.fetchUserPosts(USER_ID, 10, null);

        // then
        assertThat(result.data())
                .extracting(XPostsResponse.Post::id)
                .containsExactlyInAnyOrder("100", "200");
    }

    // =========================================================
    // 전체 Response 검증
    // =========================================================

    @Test
    @DisplayName("HTTP 응답 Body가 없으면 예외가 발생한다")
    void fetchUserPostsWithEmptyBody() {
        // given
        wireMock.stubFor(
                get(urlPathEqualTo(REQUEST_PATH))
                        .willReturn(aResponse()
                                .withStatus(200)
                                .withHeader(
                                        "Content-Type",
                                        "application/json"
                                ))
        );

        // when & then
        assertInvalidResponse();
    }

    @Test
    @DisplayName("응답 Body가 JSON null이면 예외가 발생한다")
    void fetchUserPostsWithNullBody() {
        // given
        stubResponse("null");

        // when & then
        assertInvalidResponse();
    }

    // =========================================================
    // Meta 검증
    // =========================================================

    @ParameterizedTest
    @ValueSource(strings = {
            "{}",
            "{\"meta\":null}",
            "{\"meta\":{}}",
            "{\"meta\":{\"result_count\":null}}",
            "{\"meta\":{\"result_count\":-1}}"
    })
    @DisplayName("Meta 또는 resultCount가 유효하지 않으면 예외가 발생한다")
    void fetchUserPostsWithInvalidMeta(String body) {
        // given
        stubResponse(body);

        // when & then
        assertInvalidResponse();
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 2, 10})
    @DisplayName("resultCount와 실제 게시물 개수가 다르면 예외가 발생한다")
    void fetchUserPostsWithInvalidResultCount(int resultCount) {
        // given
        stubResponse(createResponse(
                validPost("100"),
                resultCount
        ));

        // when & then
        assertInvalidResponse();
    }

    // =========================================================
    // 정상적인 빈 응답
    // =========================================================

    @ParameterizedTest
    @ValueSource(strings = {
            """
            {
                "meta": {
                    "result_count": 0
                }
            }
            """,
            """
            {
                "data": null,
                "meta": {
                    "result_count": 0
                }
            }
            """,
            """
            {
                "data": [],
                "meta": {
                    "result_count": 0
                }
            }
            """
    })
    @DisplayName("조회 결과가 0개이면 null이 아닌 빈 List를 반환한다")
    void fetchUserPostsWithEmptyData(String body) {
        // given
        stubResponse(body);

        // when
        XPostsResponse result =
                xClient.fetchUserPosts(USER_ID, 10, null);

        // then
        assertThat(result.data())
                .isNotNull()
                .isEmpty();

        assertThat(result.meta().resultCount()).isZero();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            """
            {
                "meta": {
                    "result_count": 1
                }
            }
            """,
            """
            {
                "data": null,
                "meta": {
                    "result_count": 1
                }
            }
            """,
            """
            {
                "data": [],
                "meta": {
                    "result_count": 1
                }
            }
            """
    })
    @DisplayName("data가 없지만 resultCount가 양수이면 예외가 발생한다")
    void fetchUserPostsWithMissingData(String body) {
        // given
        stubResponse(body);

        // when & then
        assertInvalidResponse();
    }

    // =========================================================
    // 개별 Post 검증
    // =========================================================

    @ParameterizedTest
    @ValueSource(strings = {
            "null",
            "{}",
            """
            {
                "text": "news",
                "created_at": "2025-01-01T10:00:00Z"
            }
            """,
            """
            {
                "id": null,
                "text": "news",
                "created_at": "2025-01-01T10:00:00Z"
            }
            """,
            """
            {
                "id": "",
                "text": "news",
                "created_at": "2025-01-01T10:00:00Z"
            }
            """,
            """
            {
                "id": "   ",
                "text": "news",
                "created_at": "2025-01-01T10:00:00Z"
            }
            """,
            """
            {
                "id": " NULL ",
                "text": "news",
                "created_at": "2025-01-01T10:00:00Z"
            }
            """
    })
    @DisplayName("Post 또는 ID가 유효하지 않으면 해당 게시물만 제외한다")
    void fetchUserPostsWithInvalidPostId(String invalidPost) {
        // given
        stubResponse(createResponse(
                validPost("100") + "," + invalidPost,
                2
        ));

        // when
        XPostsResponse result =
                xClient.fetchUserPosts(USER_ID, 10, null);

        // then
        assertThat(result.data())
                .extracting(XPostsResponse.Post::id)
                .containsExactly("100");
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "null",
            "\"\"",
            "\"   \"",
            "\"null\"",
            "\" NULL \""
    })
    @DisplayName("게시물 내용이 유효하지 않으면 해당 게시물만 제외한다")
    void fetchUserPostsWithInvalidText(String invalidText) {
        // given
        String invalidPost = """
                {
                    "id": "200",
                    "text": %s,
                    "created_at": "2025-01-01T10:00:00Z"
                }
                """.formatted(invalidText);

        stubResponse(createResponse(
                validPost("100") + "," + invalidPost,
                2
        ));

        // when
        XPostsResponse result =
                xClient.fetchUserPosts(USER_ID, 10, null);

        // then
        assertThat(result.data())
                .extracting(XPostsResponse.Post::id)
                .containsExactly("100");
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "null",
            "\"\"",
            "\"   \"",
            "\"null\"",
            "\" NULL \"",
            "\"invalid-date\"",
            "\"2025-01-01\"",
            "\"2025-01-01T10:00:00\"",
            "\"9999-01-01T10:00:00Z\""
    })
    @DisplayName("게시물 작성 시간이 유효하지 않으면 해당 게시물만 제외한다")
    void fetchUserPostsWithInvalidCreatedAt(
            String invalidCreatedAt
    ) {
        // given
        String invalidPost = """
                {
                    "id": "200",
                    "text": "Liverpool news",
                    "created_at": %s
                }
                """.formatted(invalidCreatedAt);

        stubResponse(createResponse(
                validPost("100") + "," + invalidPost,
                2
        ));

        // when
        XPostsResponse result =
                xClient.fetchUserPosts(USER_ID, 10, null);

        // then
        assertThat(result.data())
                .extracting(XPostsResponse.Post::id)
                .containsExactly("100");
    }

    @Test
    @DisplayName("모든 게시물이 유효하지 않으면 예외가 발생한다")
    void fetchUserPostsWithAllInvalidPosts() {
        // given
        stubResponse(createResponse(
                """
                null,
                {},
                {
                    "id": "100",
                    "text": null,
                    "created_at": "2025-01-01T10:00:00Z"
                }
                """,
                3
        ));

        // when & then
        assertInvalidResponse();
    }

    @Test
    @DisplayName("필터링 이후에도 원본 resultCount를 유지한다")
    void preserveOriginalResultCount() {
        // given
        stubResponse(createResponse(
                validPost("100") + ",null",
                2
        ));

        // when
        XPostsResponse result =
                xClient.fetchUserPosts(USER_ID, 10, null);

        // then
        assertThat(result.data()).hasSize(1);
        assertThat(result.meta().resultCount()).isEqualTo(2);
    }

    // =========================================================
    // 중복 게시물 검증
    // =========================================================

    @Test
    @DisplayName("동일한 외부 게시물 ID는 한 번만 반환한다")
    void fetchUserPostsWithDuplicates() {
        // given
        stubResponse(createResponse(
                String.join(
                        ",",
                        validPost("100"),
                        validPost("200"),
                        validPost("100"),
                        validPost("300"),
                        validPost("200")
                ),
                5
        ));

        // when
        XPostsResponse result =
                xClient.fetchUserPosts(USER_ID, 10, null);

        // then
        assertThat(result.data())
                .extracting(XPostsResponse.Post::id)
                .containsExactlyInAnyOrder("100", "200", "300");

        assertThat(result.meta().resultCount()).isEqualTo(5);
    }

    @Test
    @DisplayName("동일 ID의 정상 게시물이 중복되면 최초 게시물을 유지한다")
    void keepFirstValidDuplicatePost() {
        // given
        stubResponse(createResponse(
                """
                {
                    "id": "100",
                    "text": "first content",
                    "created_at": "2025-01-01T10:00:00Z"
                },
                {
                    "id": "100",
                    "text": "second content",
                    "created_at": "2025-01-01T11:00:00Z"
                }
                """,
                2
        ));

        // when
        XPostsResponse result =
                xClient.fetchUserPosts(USER_ID, 10, null);

        // then
        assertThat(result.data()).hasSize(1);

        assertThat(result.data().getFirst().text())
                .isEqualTo("first content");
    }

    @Test
    @DisplayName("중복 ID의 첫 번째 게시물이 비정상이면 다음 정상 게시물을 유지한다")
    void keepValidPostAfterInvalidDuplicate() {
        // given
        stubResponse(createResponse(
                """
                {
                    "id": "100",
                    "text": null,
                    "created_at": "2025-01-01T10:00:00Z"
                },
                {
                    "id": "100",
                    "text": "valid content",
                    "created_at": "2025-01-01T10:00:00Z"
                }
                """,
                2
        ));

        // when
        XPostsResponse result =
                xClient.fetchUserPosts(USER_ID, 10, null);

        // then
        assertThat(result.data()).hasSize(1);

        assertThat(result.data().getFirst().id())
                .isEqualTo("100");

        assertThat(result.data().getFirst().text())
                .isEqualTo("valid content");
    }

    // =========================================================
    // 불변 리스트 검증
    // =========================================================

    @Test
    @DisplayName("검증된 게시물 목록은 수정할 수 없다")
    void fetchImmutablePosts() {
        // given
        stubResponse(createResponse(validPost("100"), 1));

        // when
        XPostsResponse result =
                xClient.fetchUserPosts(USER_ID, 10, null);

        // then
        assertThatThrownBy(() -> result.data().clear())
                .isInstanceOf(UnsupportedOperationException.class);
    }

    // =========================================================
    // Errors 검증
    // =========================================================

    @Test
    @DisplayName("정상 게시물 없이 errors만 존재하면 예외가 발생한다")
    void fetchUserPostsWithErrorsOnly() {
        // given
        stubResponse("""
                {
                    "errors": [
                        {
                            "title": "Not Found Error",
                            "detail": "User not found",
                            "type": "resource-not-found"
                        }
                    ]
                }
                """);

        // when & then
        assertInvalidResponse();
    }

    @Test
    @DisplayName("게시물이 없고 errors가 존재하면 resultCount가 0이어도 예외가 발생한다")
    void fetchEmptyDataWithErrors() {
        // given
        stubResponse("""
                {
                    "data": [],
                    "meta": {
                        "result_count": 0
                    },
                    "errors": [
                        {
                            "title": "Not Found Error",
                            "detail": "User not found"
                        }
                    ]
                }
                """);

        // when & then
        assertInvalidResponse();
    }

    @Test
    @DisplayName("정상 게시물과 errors가 함께 존재하면 정상 게시물을 반환한다")
    void fetchUserPostsWithPartialErrors() {
        // given
        stubResponse("""
                {
                    "data": [
                        {
                            "id": "100",
                            "text": "Chelsea news",
                            "created_at": "2025-01-01T10:00:00Z"
                        }
                    ],
                    "meta": {
                        "result_count": 1
                    },
                    "errors": [
                        {
                            "title": "Not Found Error",
                            "detail": "Some resource not found",
                            "type": "resource-not-found"
                        }
                    ]
                }
                """);

        // when
        XPostsResponse result =
                xClient.fetchUserPosts(USER_ID, 10, null);

        // then
        assertThat(result.data())
                .extracting(XPostsResponse.Post::id)
                .containsExactly("100");

        assertThat(result.errors()).hasSize(1);
    }

    // =========================================================
    // HTTP 오류
    // =========================================================

    @ParameterizedTest
    @ValueSource(ints = {400, 401, 403, 404, 429, 500, 503})
    @DisplayName("X API가 HTTP 오류를 반환하면 예외가 전파된다")
    void fetchUserPostsWithHttpError(int statusCode) {
        // given
        wireMock.stubFor(
                get(urlPathEqualTo(REQUEST_PATH))
                        .willReturn(aResponse()
                                .withStatus(statusCode)
                                .withHeader(
                                        "Content-Type",
                                        "application/json"
                                )
                                .withBody("""
                                        {
                                            "title": "API Error",
                                            "status": %d
                                        }
                                        """.formatted(statusCode)))
        );

        // when & then
        assertThatThrownBy(() ->
                xClient.fetchUserPosts(USER_ID, 10, null)
        )
                .isInstanceOf(RestClientResponseException.class)
                .satisfies(exception -> {
                    RestClientResponseException responseException =
                            (RestClientResponseException) exception;

                    assertThat(responseException.getStatusCode().value())
                            .isEqualTo(statusCode);
                });
    }

    // =========================================================
    // Test Fixture
    // =========================================================

    private void stubResponse(String body) {
        wireMock.stubFor(
                get(urlPathEqualTo(REQUEST_PATH))
                        .willReturn(aResponse()
                                .withStatus(200)
                                .withHeader(
                                        "Content-Type",
                                        "application/json"
                                )
                                .withBody(body))
        );
    }

    private String validPost(String id) {
        return """
                {
                    "id": "%s",
                    "text": "content-%s",
                    "created_at": "%s"
                }
                """.formatted(id, id, CREATED_AT);
    }

    private String createResponse(
            String posts,
            int resultCount
    ) {
        return """
                {
                    "data": [
                        %s
                    ],
                    "meta": {
                        "result_count": %d
                    }
                }
                """.formatted(posts, resultCount);
    }

    private void assertInvalidResponse() {
        assertThatThrownBy(() ->
                xClient.fetchUserPosts(USER_ID, 10, null)
        ).isInstanceOf(
                InvalidXUserPostResponseException.class
        );
    }
}