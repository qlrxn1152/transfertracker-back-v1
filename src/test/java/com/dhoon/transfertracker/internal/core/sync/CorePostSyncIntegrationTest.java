package com.dhoon.transfertracker.internal.core.sync;

import com.dhoon.transfertracker.config.QueryDslConfig;
import com.dhoon.transfertracker.external.openai.client.OpenAiClient;
import com.dhoon.transfertracker.external.openai.exception.OpenAiApiException;
import com.dhoon.transfertracker.external.x.client.XClient;
import com.dhoon.transfertracker.internal.core.domain.CorePost;
import com.dhoon.transfertracker.internal.core.repository.CorePostRepository;
import com.dhoon.transfertracker.internal.core.sync.service.CorePostCollectionService;
import com.dhoon.transfertracker.internal.core.sync.service.CorePostGenerationService;
import com.dhoon.transfertracker.internal.core.sync.service.CorePostSyncOrchestrationService;
import com.dhoon.transfertracker.internal.core.sync.service.CorePostSyncTxService;
import com.dhoon.transfertracker.internal.post.domain.PostJournalist;
import com.github.tomakehurst.wiremock.WireMockServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestClient;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.mysql.MySQLContainer;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static com.github.tomakehurst.wiremock.client.WireMock.*;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DataJpaTest
@Testcontainers
@AutoConfigureTestDatabase(
        replace = AutoConfigureTestDatabase.Replace.NONE
)
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@Import({
        QueryDslConfig.class,
        XClient.class,
        OpenAiClient.class,
        CorePostCollectionService.class,
        CorePostGenerationService.class,
        CorePostSyncTxService.class,
        CorePostSyncOrchestrationService.class,
        CorePostSyncIntegrationTest.ExternalApiTestConfig.class
})
class CorePostSyncIntegrationTest {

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

        registry.add(
                "openai.api.model",
                () -> "test-model"
        );
    }

    @Autowired
    private CorePostSyncOrchestrationService orchestrationService;

    @Autowired
    private CorePostRepository corePostRepository;

    @Autowired
    private WireMockServer wireMockServer;

    @Autowired
    private ObjectMapper objectMapper;

    private static final PostJournalist JOURNALIST =
            PostJournalist.FABRIZIO_ROMANO;

    private static final String X_API_PATH =
            "/2/users/330262748/tweets";

    private static final String OPENAI_API_PATH =
            "/v1/responses";

    private static final Instant CREATED_AT =
            Instant.parse("2025-01-01T10:00:00Z");


    @BeforeEach
    void setUp() {
        wireMockServer.resetAll();
    }


    @AfterEach
    void tearDown() {
        corePostRepository.deleteAllInBatch();
    }


    // ==================================================
    // 정상 동기화
    // ==================================================

    @Test
    @DisplayName("외부 게시물을 수집하고 가공하여 실제 DB에 저장한다")
    void syncPost() {
        // given
        stubXResponse(List.of(
                createXPost("100"),
                createXPost("200")
        ));

        stubOpenAiResponse(List.of(
                createGeneratedPost("100", "가공된 게시물 100"),
                createGeneratedPost("200", "가공된 게시물 200")
        ));

        // when
        orchestrationService.syncPost(JOURNALIST);

        // then
        List<CorePost> posts = corePostRepository.findAll();

        assertThat(posts).hasSize(2);

        assertThat(posts)
                .extracting(CorePost::getExternalPostId)
                .containsExactlyInAnyOrder("100", "200");

        assertThat(posts)
                .allSatisfy(post -> {
                    assertThat(post.getId())
                            .isNotNull();

                    assertThat(post.getJournalist())
                            .isEqualTo(JOURNALIST);

                    assertThat(post.getExternalPostCreatedAt())
                            .isEqualTo(CREATED_AT);

                    assertThat(post.getContentCreatedAt())
                            .isNotNull();

                    assertThat(post.isTransferRelated())
                            .isTrue();
                });

        assertThat(posts)
                .filteredOn(post ->
                        post.getExternalPostId().equals("100")
                )
                .singleElement()
                .satisfies(post ->
                        assertThat(post.getContent())
                                .isEqualTo("가공된 게시물 100")
                );

        assertThat(posts)
                .filteredOn(post ->
                        post.getExternalPostId().equals("200")
                )
                .singleElement()
                .satisfies(post ->
                        assertThat(post.getContent())
                                .isEqualTo("가공된 게시물 200")
                );

        wireMockServer.verify(
                1,
                getRequestedFor(urlPathEqualTo(X_API_PATH))
        );

        wireMockServer.verify(
                1,
                postRequestedFor(urlPathEqualTo(OPENAI_API_PATH))
        );
    }


    // ==================================================
    // 중복 게시물
    // ==================================================

    @Test
    @DisplayName("동일한 게시물을 다시 수집하면 중복 저장하거나 가공하지 않는다")
    void syncDuplicatePosts() {
        // given
        stubXResponse(List.of(
                createXPost("100"),
                createXPost("200")
        ));

        stubOpenAiResponse(List.of(
                createGeneratedPost("100", "가공된 게시물 100"),
                createGeneratedPost("200", "가공된 게시물 200")
        ));

        // when
        orchestrationService.syncPost(JOURNALIST);
        orchestrationService.syncPost(JOURNALIST);

        // then
        assertThat(corePostRepository.findAll())
                .hasSize(2)
                .extracting(CorePost::getExternalPostId)
                .containsExactlyInAnyOrder("100", "200");

        wireMockServer.verify(
                2,
                getRequestedFor(urlPathEqualTo(X_API_PATH))
        );

        wireMockServer.verify(
                1,
                postRequestedFor(urlPathEqualTo(OPENAI_API_PATH))
        );
    }


    // ==================================================
    // 뉴스 가치 판단
    // ==================================================

    @Test
    @DisplayName("뉴스 가치가 없는 게시물은 저장하지 않는다")
    void syncPostsWithoutNewsworthy() {
        // given
        stubXResponse(List.of(
                createXPost("100"),
                createXPost("200")
        ));

        stubOpenAiResponse(List.of(
                createGeneratedPost("100", "가공된 게시물 100"),
                createNotNewsworthyPost("200")
        ));

        // when
        orchestrationService.syncPost(JOURNALIST);

        // then
        assertThat(corePostRepository.findAll())
                .hasSize(1)
                .extracting(CorePost::getExternalPostId)
                .containsExactly("100");

        wireMockServer.verify(
                1,
                getRequestedFor(urlPathEqualTo(X_API_PATH))
        );

        wireMockServer.verify(
                1,
                postRequestedFor(urlPathEqualTo(OPENAI_API_PATH))
        );
    }


    // ==================================================
    // 기존 게시물과 신규 게시물 혼재
    // ==================================================

    @Test
    @DisplayName("기존 게시물과 신규 게시물이 혼재하면 신규 게시물만 가공하고 저장한다")
    void syncPostsWithExistingPosts() {
        // given
        corePostRepository.saveAndFlush(
                CorePost.createPost(
                        JOURNALIST,
                        "기존 게시물",
                        "100",
                        CREATED_AT,
                        true
                )
        );

        stubXResponse(List.of(
                createXPost("100"),
                createXPost("200"),
                createXPost("300")
        ));

        stubOpenAiResponse(List.of(
                createGeneratedPost("200", "가공된 게시물 200"),
                createGeneratedPost("300", "가공된 게시물 300")
        ));

        // when
        orchestrationService.syncPost(JOURNALIST);

        // then
        assertThat(corePostRepository.findAll())
                .hasSize(3)
                .extracting(CorePost::getExternalPostId)
                .containsExactlyInAnyOrder(
                        "100",
                        "200",
                        "300"
                );

        assertThat(corePostRepository.findByExternalPostId("100"))
                .hasValueSatisfying(post ->
                        assertThat(post.getContent())
                                .isEqualTo("기존 게시물")
                );

        wireMockServer.verify(
                1,
                getRequestedFor(urlPathEqualTo(X_API_PATH))
        );

        wireMockServer.verify(
                1,
                postRequestedFor(urlPathEqualTo(OPENAI_API_PATH))
        );

        // OpenAI API에 실제 전달된 게시물 검증
        var requests = wireMockServer.findAll(
                postRequestedFor(
                        urlPathEqualTo(OPENAI_API_PATH)
                )
        );

        assertThat(requests).hasSize(1);

        var requestBody = objectMapper.readTree(
                requests.getFirst().getBodyAsString()
        );

        var input = objectMapper.readTree(
                requestBody.path("input").asText()
        );

        var inputPosts = input.path("posts");

        List<String> requestedIds = new ArrayList<>();

        for (var post : inputPosts) {
            requestedIds.add(
                    post.path("externalPostId").asText()
            );
        }

        assertThat(requestedIds)
                .containsExactlyInAnyOrder("200", "300");
    }


    // ==================================================
    // X API 호출 실패
    // ==================================================

    @Test
    @DisplayName("X API 호출에 실패하면 게시물을 가공하거나 저장하지 않는다")
    void syncPostsWithXApiFailure() {
        // given
        wireMockServer.stubFor(
                get(urlPathEqualTo(X_API_PATH))
                        .willReturn(
                                aResponse().withStatus(500)
                        )
        );

        // when & then
        assertThatThrownBy(() ->
                orchestrationService.syncPost(JOURNALIST)
        ).isInstanceOf(RuntimeException.class);

        assertThat(corePostRepository.findAll())
                .isEmpty();

        wireMockServer.verify(
                1,
                getRequestedFor(urlPathEqualTo(X_API_PATH))
        );

        wireMockServer.verify(
                0,
                postRequestedFor(urlPathEqualTo(OPENAI_API_PATH))
        );
    }


    // ==================================================
    // OpenAI API 호출 실패
    // ==================================================

    @Test
    @DisplayName("OpenAI API 호출에 실패하면 게시물을 저장하지 않는다")
    void syncPostsWithOpenAiApiFailure() {
        // given
        stubXResponse(List.of(
                createXPost("100"),
                createXPost("200")
        ));

        wireMockServer.stubFor(
                post(urlPathEqualTo(OPENAI_API_PATH))
                        .willReturn(
                                aResponse().withStatus(500)
                        )
        );

        // when & then
        assertThatThrownBy(() ->
                orchestrationService.syncPost(JOURNALIST)
        ).isInstanceOf(OpenAiApiException.class);

        assertThat(corePostRepository.findAll())
                .isEmpty();

        wireMockServer.verify(
                1,
                getRequestedFor(urlPathEqualTo(X_API_PATH))
        );

        wireMockServer.verify(
                1,
                postRequestedFor(urlPathEqualTo(OPENAI_API_PATH))
        );
    }


    // ==================================================
    // OpenAI API 부분 성공
    // ==================================================

    @Test
    @DisplayName("OpenAI 응답 중 유효하지 않은 게시물을 제외하고 저장한다")
    void syncPostsWithPartiallyInvalidGenerationResponse() {
        // given
        stubXResponse(List.of(
                createXPost("100"),
                createXPost("200"),
                createXPost("300")
        ));

        stubOpenAiResponse(List.of(
                createGeneratedPost("100", "가공된 게시물 100"),
                createGeneratedPost("200", ""),
                createGeneratedPost("300", "가공된 게시물 300")
        ));

        // when
        orchestrationService.syncPost(JOURNALIST);

        // then
        assertThat(corePostRepository.findAll())
                .hasSize(2)
                .extracting(CorePost::getExternalPostId)
                .containsExactlyInAnyOrder("100", "300");

        wireMockServer.verify(
                1,
                getRequestedFor(urlPathEqualTo(X_API_PATH))
        );

        wireMockServer.verify(
                1,
                postRequestedFor(urlPathEqualTo(OPENAI_API_PATH))
        );
    }


    // ==================================================
    // 빈 게시물 응답
    // ==================================================

    @Test
    @DisplayName("수집할 게시물이 없으면 가공하거나 저장하지 않는다")
    void syncPostsWithEmptyXResponse() {
        // given
        stubXResponse(List.of());

        // when
        orchestrationService.syncPost(JOURNALIST);

        // then
        assertThat(corePostRepository.findAll())
                .isEmpty();

        wireMockServer.verify(
                1,
                getRequestedFor(urlPathEqualTo(X_API_PATH))
        );

        wireMockServer.verify(
                0,
                postRequestedFor(urlPathEqualTo(OPENAI_API_PATH))
        );
    }


    // ==================================================
    // WireMock Stub
    // ==================================================

    private void stubXResponse(
            List<Map<String, Object>> posts
    ) {
        String responseBody = objectMapper.writeValueAsString(
                Map.of(
                        "data", posts,
                        "meta", Map.of(
                                "result_count", posts.size()
                        )
                )
        );

        wireMockServer.stubFor(
                get(urlPathEqualTo(X_API_PATH))
                        .willReturn(
                                okJson(responseBody)
                        )
        );
    }


    private void stubOpenAiResponse(
            List<Map<String, Object>> posts
    ) {
        String outputText = objectMapper.writeValueAsString(
                Map.of("posts", posts)
        );

        String responseBody = objectMapper.writeValueAsString(
                Map.of(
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
                )
        );

        wireMockServer.stubFor(
                post(urlPathEqualTo(OPENAI_API_PATH))
                        .willReturn(
                                okJson(responseBody)
                        )
        );
    }


    // ==================================================
    // Test Fixture
    // ==================================================

    private Map<String, Object> createXPost(
            String externalPostId
    ) {
        return Map.of(
                "id", externalPostId,
                "text", "original-content-" + externalPostId,
                "created_at", CREATED_AT.toString()
        );
    }


    private Map<String, Object> createGeneratedPost(
            String externalPostId,
            String content
    ) {
        return Map.of(
                "externalPostId", externalPostId,
                "newsworthy", true,
                "transferRelated", true,
                "generationContent", content
        );
    }


    private Map<String, Object> createNotNewsworthyPost(
            String externalPostId
    ) {
        Map<String, Object> post = new HashMap<>();

        post.put("externalPostId", externalPostId);
        post.put("newsworthy", false);
        post.put("transferRelated", false);
        post.put("generationContent", null);

        return post;
    }


    // ==================================================
    // Test Configuration
    // ==================================================

    @TestConfiguration(proxyBeanMethods = false)
    static class ExternalApiTestConfig {

        @Bean(initMethod = "start", destroyMethod = "stop")
        WireMockServer wireMockServer() {
            return new WireMockServer(
                    wireMockConfig().dynamicPort()
            );
        }


        @Bean("xRestClient")
        RestClient xRestClient(
                WireMockServer wireMockServer
        ) {
            return RestClient.builder()
                    .baseUrl(wireMockServer.baseUrl())
                    .build();
        }


        @Bean("openAiRestClient")
        RestClient openAiRestClient(
                WireMockServer wireMockServer
        ) {
            return RestClient.builder()
                    .baseUrl(wireMockServer.baseUrl())
                    .build();
        }


        @Bean
        ObjectMapper objectMapper() {
            return JsonMapper.builder().build();
        }
    }
}