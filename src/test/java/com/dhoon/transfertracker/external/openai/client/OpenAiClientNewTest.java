package com.dhoon.transfertracker.external.openai.client;

import com.dhoon.transfertracker.external.openai.dto.request.CorePostGenerationRequest;
import com.dhoon.transfertracker.external.openai.dto.response.CorePostGenerationResponse;
import com.dhoon.transfertracker.external.openai.exception.InvalidGenerationPostRequestException;
import com.dhoon.transfertracker.external.openai.exception.InvalidGenerationPostResponseException;
import com.dhoon.transfertracker.external.openai.exception.OpenAiApiException;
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
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

import static com.github.tomakehurst.wiremock.client.WireMock.*;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

class OpenAiClientNewTest {

    @RegisterExtension
    static WireMockExtension wireMock =
            WireMockExtension.newInstance()
                    .options(wireMockConfig().dynamicPort())
                    .build();

    private static final String REQUEST_PATH = "/v1/responses";
    private static final String MODEL = "test-model";

    private OpenAiClient openAiClient;
    private ObjectMapper objectMapper;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {

        objectMapper = JsonMapper.builder().build();

        RestClient restClient = RestClient.builder()
                .baseUrl(wireMock.baseUrl())
                .build();

        ObjectProvider<ExternalApiMetrics> metricsProvider =
                mock(ObjectProvider.class);

        openAiClient = new OpenAiClient(
                restClient,
                objectMapper,
                MODEL,
                metricsProvider
        );
    }


    // ==================================================
    // Request 검증
    // ==================================================

    @Test
    @DisplayName("요청 객체가 null이면 예외가 발생한다")
    void generateCorePostWithNullRequest() {
        assertInvalidRequest(null);
    }


    @Test
    @DisplayName("요청 게시물 목록이 null이면 예외가 발생한다")
    void generateCorePostWithNullPosts() {
        assertInvalidRequest(
                new CorePostGenerationRequest(null)
        );
    }


    @Test
    @DisplayName("요청 게시물 목록이 비어 있으면 예외가 발생한다")
    void generateCorePostWithEmptyPosts() {
        assertInvalidRequest(
                new CorePostGenerationRequest(List.of())
        );
    }


    @Test
    @DisplayName("요청 게시물에 null 객체가 포함되면 예외가 발생한다")
    void generateCorePostWithNullPost() {

        CorePostGenerationRequest request =
                new CorePostGenerationRequest(
                        Arrays.asList(createRequestPost("100"), null)
                );

        assertInvalidRequest(request);
    }


    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "null", " NULL "})
    @DisplayName("요청 게시물 ID가 유효하지 않으면 예외가 발생한다")
    void generateCorePostWithInvalidId(String externalPostId) {

        CorePostGenerationRequest request =
                new CorePostGenerationRequest(
                        List.of(
                                new CorePostGenerationRequest.Post(
                                        externalPostId,
                                        "Fabrizio Romano",
                                        "Chelsea transfer news"
                                )
                        )
                );

        assertInvalidRequest(request);
    }


    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "null", " NULL "})
    @DisplayName("기자 이름이 유효하지 않으면 예외가 발생한다")
    void generateCorePostWithInvalidJournalistName(
            String journalistName
    ) {

        CorePostGenerationRequest request =
                new CorePostGenerationRequest(
                        List.of(
                                new CorePostGenerationRequest.Post(
                                        "100",
                                        journalistName,
                                        "Chelsea transfer news"
                                )
                        )
                );

        assertInvalidRequest(request);
    }


    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "null", " NULL "})
    @DisplayName("요청 게시물 내용이 유효하지 않으면 예외가 발생한다")
    void generateCorePostWithInvalidContent(String content) {

        CorePostGenerationRequest request =
                new CorePostGenerationRequest(
                        List.of(
                                new CorePostGenerationRequest.Post(
                                        "100",
                                        "Fabrizio Romano",
                                        content
                                )
                        )
                );

        assertInvalidRequest(request);
    }


    @Test
    @DisplayName("요청 게시물 ID가 중복되면 예외가 발생한다")
    void generateCorePostWithDuplicateRequestIds() {

        CorePostGenerationRequest request =
                createRequest("100", "100");

        assertInvalidRequest(request);
    }


    // ==================================================
    // HTTP 요청 검증
    // ==================================================

    @Test
    @DisplayName("OpenAI API에 올바른 요청 Body를 전달한다")
    void generateCorePostRequestBody() {

        // given
        stubGeneratedResponse(validPost("100"));

        CorePostGenerationRequest request =
                createRequest("100");

        // when
        openAiClient.generateCorePost(request);

        // then
        wireMock.verify(
                1,
                postRequestedFor(urlEqualTo(REQUEST_PATH))
                        .withRequestBody(
                                matchingJsonPath(
                                        "$.model",
                                        equalTo(MODEL)
                                )
                        )
                        .withRequestBody(
                                matchingJsonPath(
                                        "$.instructions",
                                        containing("VEYRO")
                                )
                        )
                        .withRequestBody(
                                matchingJsonPath(
                                        "$.input",
                                        equalToJson(
                                                objectMapper.writeValueAsString(
                                                        request
                                                )
                                        )
                                )
                        )
        );
    }


    // ==================================================
    // 정상 응답
    // ==================================================

    @Test
    @DisplayName("정상적인 OpenAI 응답을 DTO로 변환한다")
    void generateCorePost() {

        // given
        stubGeneratedResponse("""
                {
                    "externalPostId": "100",
                    "newsworthy": true,
                    "transferRelated": true,
                    "generationContent": "첼시가 선수 영입을 추진하고 있다."
                }
                """);

        // when
        CorePostGenerationResponse result =
                openAiClient.generateCorePost(createRequest("100"));

        // then
        assertThat(result.posts()).hasSize(1);

        CorePostGenerationResponse.Post post =
                result.posts().getFirst();

        assertThat(post.externalPostId()).isEqualTo("100");
        assertThat(post.newsworthy()).isTrue();
        assertThat(post.transferRelated()).isTrue();

        assertThat(post.generationContent())
                .isEqualTo("첼시가 선수 영입을 추진하고 있다.");
    }


    @Test
    @DisplayName("여러 게시물의 가공 결과를 모두 반환한다")
    void generateMultipleCorePosts() {

        // given
        stubGeneratedResponse(
                validPost("100"),
                validPost("200"),
                validPost("300")
        );

        // when
        CorePostGenerationResponse result =
                openAiClient.generateCorePost(
                        createRequest("100", "200", "300")
                );

        // then
        assertThat(result.posts())
                .extracting(CorePostGenerationResponse.Post::externalPostId)
                .containsExactlyInAnyOrder("100", "200", "300");
    }


    // ==================================================
    // OpenAI 전체 응답 구조 검증
    // ==================================================

    @Test
    @DisplayName("HTTP 응답 Body가 비어 있으면 예외가 발생한다")
    void generateCorePostWithEmptyBody() {

        wireMock.stubFor(
                post(urlEqualTo(REQUEST_PATH))
                        .willReturn(aResponse()
                                .withStatus(200)
                                .withHeader(
                                        "Content-Type",
                                        "application/json"
                                ))
        );

        assertOpenAiApiException();
    }


    @ParameterizedTest
    @ValueSource(strings = {
            "null",
            "{}",
            "{\"output\":null}",
            "{\"output\":[]}",
            "{\"output\":{}}"
    })
    @DisplayName("OpenAI output 구조가 유효하지 않으면 예외가 발생한다")
    void generateCorePostWithInvalidOutput(String body) {

        stubHttpResponse(200, body);

        assertOpenAiApiException();
    }


    @ParameterizedTest
    @ValueSource(strings = {
            """
            {
                "output": [
                    {"type": "reasoning"}
                ]
            }
            """,
            """
            {
                "output": [
                    {"type": "message", "content": []}
                ]
            }
            """,
            """
            {
                "output": [
                    {
                        "type": "message",
                        "content": [
                            {"type": "output_text", "text": ""}
                        ]
                    }
                ]
            }
            """,
            """
            {
                "output": [
                    {
                        "type": "message",
                        "content": [
                            {"type": "output_text", "text": "   "}
                        ]
                    }
                ]
            }
            """,
            """
            {
                "output": [
                    {
                        "type": "message",
                        "content": [
                            {"type": "refusal", "refusal": "refused"}
                        ]
                    }
                ]
            }
            """
    })
    @DisplayName("유효한 output_text가 없으면 예외가 발생한다")
    void generateCorePostWithoutOutputText(String body) {

        stubHttpResponse(200, body);

        assertOpenAiApiException();
    }


    @Test
    @DisplayName("생성된 텍스트가 JSON 형식이 아니면 예외가 발생한다")
    void generateCorePostWithInvalidJson() {

        stubOutputText("This is not JSON.");

        assertOpenAiApiException();
    }


    @ParameterizedTest
    @ValueSource(strings = {
            "null",
            "{}",
            "{\"posts\":null}",
            "{\"posts\":[]}"
    })
    @DisplayName("가공 응답 객체 또는 게시물 목록이 유효하지 않으면 예외가 발생한다")
    void generateCorePostWithInvalidGenerationResponse(
            String outputText
    ) {

        stubOutputText(outputText);

        assertInvalidResponse(createRequest("100"));
    }


    // ==================================================
    // 외부 게시물 ID 검증
    // ==================================================

    @Test
    @DisplayName("요청하지 않은 게시물 ID는 제외한다")
    void excludeUnknownExternalPostId() {

        // given
        stubGeneratedResponse(
                validPost("100"),
                validPost("999")
        );

        // when
        CorePostGenerationResponse result =
                openAiClient.generateCorePost(createRequest("100"));

        // then
        assertThat(result.posts())
                .extracting(CorePostGenerationResponse.Post::externalPostId)
                .containsExactly("100");
    }


    @Test
    @DisplayName("요청한 게시물이 일부 누락되어도 정상 응답은 반환한다")
    void generateCorePostWithMissingIds() {

        // given
        stubGeneratedResponse(validPost("100"));

        // when
        CorePostGenerationResponse result =
                openAiClient.generateCorePost(
                        createRequest("100", "200", "300")
                );

        // then
        assertThat(result.posts())
                .extracting(CorePostGenerationResponse.Post::externalPostId)
                .containsExactly("100");
    }


    @Test
    @DisplayName("응답에 요청하지 않은 ID만 존재하면 예외가 발생한다")
    void generateCorePostWithOnlyUnknownIds() {

        stubGeneratedResponse(
                validPost("900"),
                validPost("999")
        );

        assertInvalidResponse(createRequest("100"));
    }


    @ParameterizedTest
    @ValueSource(strings = {
            "null",
            "\"\"",
            "\"   \"",
            "\"null\"",
            "\" NULL \""
    })
    @DisplayName("응답 게시물 ID가 유효하지 않으면 해당 게시물을 제외한다")
    void generateCorePostWithInvalidResponseId(String invalidId) {

        // given
        String invalidPost = """
                {
                    "externalPostId": %s,
                    "newsworthy": true,
                    "transferRelated": true,
                    "generationContent": "축구 소식"
                }
                """.formatted(invalidId);

        stubGeneratedResponse(
                validPost("100"),
                invalidPost
        );

        // when
        CorePostGenerationResponse result =
                openAiClient.generateCorePost(
                        createRequest("100", "200")
                );

        // then
        assertThat(result.posts())
                .extracting(CorePostGenerationResponse.Post::externalPostId)
                .containsExactly("100");
    }


    // ==================================================
    // Newsworthy 및 필드 검증
    // ==================================================

    @Test
    @DisplayName("이적과 관련 없는 정상 축구 소식도 반환한다")
    void generateNonTransferNews() {

        // given
        stubGeneratedResponse("""
                {
                    "externalPostId": "100",
                    "newsworthy": true,
                    "transferRelated": false,
                    "generationContent": "첼시의 주전 선수가 부상을 당했다."
                }
                """);

        // when
        CorePostGenerationResponse result =
                openAiClient.generateCorePost(createRequest("100"));

        // then
        assertThat(result.posts()).hasSize(1);
        assertThat(result.posts().getFirst().newsworthy()).isTrue();
        assertThat(result.posts().getFirst().transferRelated()).isFalse();
    }


    @Test
    @DisplayName("뉴스 가치가 없는 게시물도 정상 분석 결과로 반환한다")
    void generateNotNewsworthyPost() {

        // given
        stubGeneratedResponse("""
                {
                    "externalPostId": "100",
                    "newsworthy": false,
                    "transferRelated": false,
                    "generationContent": null
                }
                """);

        // when
        CorePostGenerationResponse result =
                openAiClient.generateCorePost(createRequest("100"));

        // then
        assertThat(result.posts()).hasSize(1);

        CorePostGenerationResponse.Post post =
                result.posts().getFirst();

        assertThat(post.newsworthy()).isFalse();
        assertThat(post.transferRelated()).isFalse();
        assertThat(post.generationContent()).isNull();
    }


    @ParameterizedTest
    @ValueSource(strings = {
            """
            {
                "externalPostId": "200",
                "newsworthy": null,
                "transferRelated": true,
                "generationContent": "축구 소식"
            }
            """,
            """
            {
                "externalPostId": "200",
                "transferRelated": true,
                "generationContent": "축구 소식"
            }
            """,
            """
            {
                "externalPostId": "200",
                "newsworthy": true,
                "transferRelated": null,
                "generationContent": "축구 소식"
            }
            """,
            """
            {
                "externalPostId": "200",
                "newsworthy": true,
                "generationContent": "축구 소식"
            }
            """
    })
    @DisplayName("필수 Boolean 필드가 누락되면 해당 게시물을 제외한다")
    void generateCorePostWithInvalidBooleanFields(
            String invalidPost
    ) {

        assertOnlyValidPostReturned(invalidPost);
    }


    @ParameterizedTest
    @ValueSource(strings = {
            "null",
            "\"\"",
            "\"   \"",
            "\"null\"",
            "\" NULL \""
    })
    @DisplayName("뉴스 가치가 있지만 가공 콘텐츠가 유효하지 않으면 제외한다")
    void generateCorePostWithInvalidGenerationContent(
            String invalidContent
    ) {

        String invalidPost = """
                {
                    "externalPostId": "200",
                    "newsworthy": true,
                    "transferRelated": true,
                    "generationContent": %s
                }
                """.formatted(invalidContent);

        assertOnlyValidPostReturned(invalidPost);
    }


    @ParameterizedTest
    @ValueSource(strings = {
            """
            {
                "externalPostId": "200",
                "newsworthy": false,
                "transferRelated": true,
                "generationContent": null
            }
            """,
            """
            {
                "externalPostId": "200",
                "newsworthy": false,
                "transferRelated": false,
                "generationContent": "축구 소식"
            }
            """
    })
    @DisplayName("필드 간 논리적 정합성이 맞지 않으면 해당 게시물을 제외한다")
    void generateCorePostWithInconsistentFields(String invalidPost) {

        assertOnlyValidPostReturned(invalidPost);
    }


    @Test
    @DisplayName("응답 게시물 객체가 null이면 해당 게시물을 제외한다")
    void generateCorePostWithNullResponsePost() {

        assertOnlyValidPostReturned("null");
    }


    // ==================================================
    // 콘텐츠 길이 검증
    // ==================================================

    @ParameterizedTest
    @ValueSource(ints = {1, 319, 320})
    @DisplayName("콘텐츠 길이가 320자 이하이면 정상적으로 반환한다")
    void generateCorePostWithValidContentLength(int length) {

        // given
        String content = "가".repeat(length);

        stubGeneratedResponse(
                createGeneratedPost("100", content)
        );

        // when
        CorePostGenerationResponse result =
                openAiClient.generateCorePost(createRequest("100"));

        // then
        assertThat(result.posts()).hasSize(1);

        assertThat(result.posts().getFirst().generationContent())
                .hasSize(length);
    }


    @ParameterizedTest
    @ValueSource(ints = {321, 500})
    @DisplayName("콘텐츠 길이가 320자를 초과하면 해당 게시물을 제외한다")
    void generateCorePostWithInvalidContentLength(int length) {

        String invalidPost =
                createGeneratedPost("200", "가".repeat(length));

        assertOnlyValidPostReturned(invalidPost);
    }


    // ==================================================
    // 중복 ID 전체 무효 처리
    // ==================================================

    @Test
    @DisplayName("동일 ID의 정상 응답이 중복되면 모든 해당 결과를 제외한다")
    void excludeDuplicateValidPosts() {

        // given
        stubGeneratedResponse(
                validPost("100"),
                validPost("200"),
                validPost("100")
        );

        // when
        CorePostGenerationResponse result =
                openAiClient.generateCorePost(
                        createRequest("100", "200")
                );

        // then
        assertThat(result.posts())
                .extracting(CorePostGenerationResponse.Post::externalPostId)
                .containsExactly("200");
    }


    @Test
    @DisplayName("정상 응답 이후 동일 ID의 비정상 응답이 등장해도 모두 제외한다")
    void excludeValidThenInvalidDuplicate() {

        // given
        stubGeneratedResponse(
                validPost("100"),
                validPost("200"),
                invalidContentPost("100")
        );

        // when
        CorePostGenerationResponse result =
                openAiClient.generateCorePost(
                        createRequest("100", "200")
                );

        // then
        assertThat(result.posts())
                .extracting(CorePostGenerationResponse.Post::externalPostId)
                .containsExactly("200");
    }


    @Test
    @DisplayName("비정상 응답 이후 동일 ID의 정상 응답이 등장해도 모두 제외한다")
    void excludeInvalidThenValidDuplicate() {

        // given
        stubGeneratedResponse(
                invalidContentPost("100"),
                validPost("200"),
                validPost("100")
        );

        // when
        CorePostGenerationResponse result =
                openAiClient.generateCorePost(
                        createRequest("100", "200")
                );

        // then
        assertThat(result.posts())
                .extracting(CorePostGenerationResponse.Post::externalPostId)
                .containsExactly("200");
    }


    @Test
    @DisplayName("동일 ID가 세 번 등장해도 최종 정상 목록에 추가되지 않는다")
    void excludeTripleDuplicatePosts() {

        // given
        stubGeneratedResponse(
                validPost("100"),
                validPost("200"),
                validPost("100"),
                validPost("100")
        );

        // when
        CorePostGenerationResponse result =
                openAiClient.generateCorePost(
                        createRequest("100", "200")
                );

        // then
        assertThat(result.posts())
                .extracting(CorePostGenerationResponse.Post::externalPostId)
                .containsExactly("200");
    }


    @Test
    @DisplayName("중복 제거 이후 유효한 게시물이 없으면 예외가 발생한다")
    void generateCorePostWithAllDuplicatePosts() {

        stubGeneratedResponse(
                validPost("100"),
                validPost("100")
        );

        assertInvalidResponse(createRequest("100"));
    }


    // ==================================================
    // 부분 성공 및 전체 실패
    // ==================================================

    @Test
    @DisplayName("정상, 비정상, 중복, 미요청 게시물이 혼합되어도 정상 결과만 반환한다")
    void generateCorePostWithMixedResponse() {

        // given
        stubGeneratedResponse(
                validPost("100"),
                validPost("200"),
                invalidContentPost("300"),
                validPost("200"),
                validPost("999"),
                validPost("500")
        );

        // when
        CorePostGenerationResponse result =
                openAiClient.generateCorePost(
                        createRequest(
                                "100",
                                "200",
                                "300",
                                "400",
                                "500"
                        )
                );

        // then
        assertThat(result.posts())
                .extracting(CorePostGenerationResponse.Post::externalPostId)
                .containsExactlyInAnyOrder("100", "500");
    }


    @Test
    @DisplayName("모든 가공 결과가 유효하지 않으면 예외가 발생한다")
    void generateCorePostWithAllInvalidPosts() {

        stubGeneratedResponse(
                "null",
                invalidContentPost("100"),
                invalidContentPost("200")
        );

        assertInvalidResponse(createRequest("100", "200"));
    }


    // ==================================================
    // 반환 계약
    // ==================================================

    @Test
    @DisplayName("검증된 응답 게시물 목록은 수정할 수 없다")
    void returnImmutablePosts() {

        // given
        stubGeneratedResponse(validPost("100"));

        // when
        CorePostGenerationResponse result =
                openAiClient.generateCorePost(createRequest("100"));

        // then
        assertThatThrownBy(() -> result.posts().clear())
                .isInstanceOf(UnsupportedOperationException.class);
    }


    // ==================================================
    // HTTP 오류
    // ==================================================

    @ParameterizedTest
    @ValueSource(ints = {400, 401, 403, 404, 429, 500, 503})
    @DisplayName("OpenAI HTTP 오류는 OpenAiApiException으로 변환한다")
    void generateCorePostWithHttpError(int statusCode) {

        // given
        stubHttpResponse(
                statusCode,
                """
                {
                    "error": {
                        "message": "API Error"
                    }
                }
                """
        );

        // when & then
        assertOpenAiApiException();
    }


    // ==================================================
    // Test Fixture
    // ==================================================

    private CorePostGenerationRequest createRequest(String... ids) {

        List<CorePostGenerationRequest.Post> posts =
                Arrays.stream(ids)
                        .map(this::createRequestPost)
                        .toList();

        return new CorePostGenerationRequest(posts);
    }


    private CorePostGenerationRequest.Post createRequestPost(
            String externalPostId
    ) {
        return new CorePostGenerationRequest.Post(
                externalPostId,
                "Fabrizio Romano",
                "content-" + externalPostId
        );
    }


    private String validPost(String externalPostId) {
        return createGeneratedPost(
                externalPostId,
                "가공된 축구 소식"
        );
    }


    private String createGeneratedPost(
            String externalPostId,
            String content
    ) {

        return objectMapper.writeValueAsString(
                new CorePostGenerationResponse.Post(
                        externalPostId,
                        true,
                        true,
                        content
                )
        );
    }


    private String invalidContentPost(String externalPostId) {

        return """
                {
                    "externalPostId": "%s",
                    "newsworthy": true,
                    "transferRelated": true,
                    "generationContent": null
                }
                """.formatted(externalPostId);
    }


    private void stubGeneratedResponse(String... posts) {

        String outputText = """
                {
                    "posts": [
                        %s
                    ]
                }
                """.formatted(String.join(",", posts));

        stubOutputText(outputText);
    }


    private void stubOutputText(String outputText) {

        Map<String, Object> response = Map.of(
                "output", List.of(
                        Map.of(
                                "type", "message",
                                "content", List.of(
                                        Map.of(
                                                "type", "output_text",
                                                "text", outputText
                                        )
                                )
                        )
                )
        );

        stubHttpResponse(
                200,
                objectMapper.writeValueAsString(response)
        );
    }


    private void stubHttpResponse(int statusCode, String body) {

        wireMock.stubFor(
                post(urlEqualTo(REQUEST_PATH))
                        .willReturn(aResponse()
                                .withStatus(statusCode)
                                .withHeader(
                                        "Content-Type",
                                        "application/json"
                                )
                                .withBody(body))
        );
    }


    private void assertInvalidRequest(
            CorePostGenerationRequest request
    ) {

        assertThatThrownBy(() ->
                openAiClient.generateCorePost(request)
        ).isInstanceOf(
                InvalidGenerationPostRequestException.class
        );

        wireMock.verify(
                0,
                postRequestedFor(urlEqualTo(REQUEST_PATH))
        );
    }


    private void assertInvalidResponse(
            CorePostGenerationRequest request
    ) {

        assertThatThrownBy(() ->
                openAiClient.generateCorePost(request)
        ).isInstanceOf(
                InvalidGenerationPostResponseException.class
        );
    }


    private void assertOpenAiApiException() {

        assertThatThrownBy(() ->
                openAiClient.generateCorePost(createRequest("100"))
        ).isInstanceOf(OpenAiApiException.class);
    }


    private void assertOnlyValidPostReturned(String invalidPost) {

        stubGeneratedResponse(
                validPost("100"),
                invalidPost
        );

        CorePostGenerationResponse result =
                openAiClient.generateCorePost(
                        createRequest("100", "200")
                );

        assertThat(result.posts())
                .extracting(CorePostGenerationResponse.Post::externalPostId)
                .containsExactly("100");
    }
}