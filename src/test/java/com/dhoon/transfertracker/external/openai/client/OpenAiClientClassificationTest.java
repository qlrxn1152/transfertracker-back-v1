package com.dhoon.transfertracker.external.openai.client;

import com.dhoon.transfertracker.external.openai.dto.request.CorePostClassificationRequest;
import com.dhoon.transfertracker.external.openai.dto.response.CorePostClassificationResponse;
import com.dhoon.transfertracker.external.openai.dto.response.CorePostClassificationResponse.PlayerInfo;
import com.dhoon.transfertracker.external.openai.exception.InvalidClassificationPostRequestException;
import com.dhoon.transfertracker.external.openai.exception.InvalidClassificationPostResponseException;
import com.dhoon.transfertracker.external.openai.exception.OpenAiApiException;
import com.github.tomakehurst.wiremock.junit5.WireMockExtension;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;
import java.util.Map;

import static com.github.tomakehurst.wiremock.client.WireMock.*;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.mock;

class OpenAiClientClassificationTest {

    private static final String API_PATH = "/v1/responses";
    private static final String MODEL = "test-model";
    private static final Long POST_ID = 100L;

    private static final String CONTENT =
            "아스널이 뉴캐슬 소속 이사크의 영입에 관심을 보이고 있습니다.";

    @RegisterExtension
    static WireMockExtension wireMock = WireMockExtension
            .newInstance()
            .options(wireMockConfig().dynamicPort())
            .build();

    private ObjectMapper objectMapper;
    private OpenAiClient openAiClient;


    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {

        objectMapper = JsonMapper.builder().build();

        RestClient restClient = RestClient.builder()
                .baseUrl(wireMock.baseUrl())
                .build();

        openAiClient = new OpenAiClient(
                restClient,
                objectMapper,
                MODEL,
                mock(ObjectProvider.class)
        );
    }


    // =========================================================
    // Request Validation
    // =========================================================

    @Test
    @DisplayName("분류 요청 객체가 null이면 예외가 발생한다")
    void classifyCorePostWithNullRequest() {

        // when && then
        assertThatThrownBy(() -> openAiClient.classifyCorePost(null))
                .isInstanceOf(
                        InvalidClassificationPostRequestException.class
                );

        verifyNoApiRequest();
    }


    @ParameterizedTest
    @NullSource
    @ValueSource(longs = {0L, -1L})
    @DisplayName("게시물 ID가 유효하지 않으면 예외가 발생한다")
    void classifyCorePostWithInvalidPostId(Long postId) {

        // given
        CorePostClassificationRequest request =
                new CorePostClassificationRequest(postId, CONTENT);

        // when && then
        assertThatThrownBy(() -> openAiClient.classifyCorePost(request))
                .isInstanceOf(
                        InvalidClassificationPostRequestException.class
                );

        verifyNoApiRequest();
    }


    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   ", "null", "NULL", " null "})
    @DisplayName("게시물 내용이 유효하지 않으면 예외가 발생한다")
    void classifyCorePostWithInvalidContent(String content) {

        // given
        CorePostClassificationRequest request =
                new CorePostClassificationRequest(POST_ID, content);

        // when && then
        assertThatThrownBy(() -> openAiClient.classifyCorePost(request))
                .isInstanceOf(
                        InvalidClassificationPostRequestException.class
                );

        verifyNoApiRequest();
    }


    // =========================================================
    // Valid Response
    // =========================================================

    @Test
    @DisplayName("정상적인 게시물 분류 응답을 반환한다")
    void classifyCorePost() {

        // given
        stubOutputText("""
                {
                    "postId": 100,
                    "teamNames": ["Arsenal", "Newcastle United"],
                    "playerInfos": [
                        {
                            "playerName": "Alexander Isak",
                            "teamName": "Newcastle United"
                        }
                    ]
                }
                """);

        // when
        CorePostClassificationResponse result =
                openAiClient.classifyCorePost(createRequest());

        // then
        assertThat(result.postId()).isEqualTo(POST_ID);

        assertThat(result.teamNames())
                .containsExactly("Arsenal", "Newcastle United");

        assertThat(result.playerInfos())
                .containsExactly(
                        new PlayerInfo(
                                "Alexander Isak",
                                "Newcastle United"
                        )
                );

        verifyApiRequest();
    }


    @Test
    @DisplayName("팀만 존재하는 분류 응답도 정상적으로 반환한다")
    void classifyCorePostWithOnlyTeams() {

        // given
        stubOutputText("""
                {
                    "postId": 100,
                    "teamNames": ["Arsenal"],
                    "playerInfos": []
                }
                """);

        // when
        CorePostClassificationResponse result =
                openAiClient.classifyCorePost(createRequest());

        // then
        assertThat(result.teamNames())
                .containsExactly("Arsenal");

        assertThat(result.playerInfos()).isEmpty();

        verifyApiRequest();
    }


    @Test
    @DisplayName("선수만 존재하는 분류 응답도 정상적으로 반환한다")
    void classifyCorePostWithOnlyPlayers() {

        // given
        stubOutputText("""
                {
                    "postId": 100,
                    "teamNames": [],
                    "playerInfos": [
                        {
                            "playerName": "Declan Rice",
                            "teamName": "Arsenal"
                        }
                    ]
                }
                """);

        // when
        CorePostClassificationResponse result =
                openAiClient.classifyCorePost(createRequest());

        // then
        assertThat(result.teamNames()).isEmpty();

        assertThat(result.playerInfos())
                .containsExactly(
                        new PlayerInfo("Declan Rice", "Arsenal")
                );

        verifyApiRequest();
    }


    @Test
    @DisplayName("관련 팀과 선수가 존재하지 않아도 정상 응답으로 처리한다")
    void classifyCorePostWithoutEntities() {

        // given
        stubOutputText("""
                {
                    "postId": 100,
                    "teamNames": [],
                    "playerInfos": []
                }
                """);

        // when
        CorePostClassificationResponse result =
                openAiClient.classifyCorePost(createRequest());

        // then
        assertThat(result.postId()).isEqualTo(POST_ID);
        assertThat(result.teamNames()).isEmpty();
        assertThat(result.playerInfos()).isEmpty();

        verifyApiRequest();
    }


    @Test
    @DisplayName("선수의 소속 팀이 null이어도 정상 응답으로 처리한다")
    void classifyCorePostWithNullPlayerTeamName() {

        // given
        stubOutputText("""
                {
                    "postId": 100,
                    "teamNames": [],
                    "playerInfos": [
                        {
                            "playerName": "Alexander Isak",
                            "teamName": null
                        }
                    ]
                }
                """);

        // when
        CorePostClassificationResponse result =
                openAiClient.classifyCorePost(createRequest());

        // then
        assertThat(result.playerInfos())
                .containsExactly(
                        new PlayerInfo("Alexander Isak", null)
                );

        verifyApiRequest();
    }


    // =========================================================
    // Response Validation
    // =========================================================

    @Test
    @DisplayName("분류 응답 객체가 null이면 예외가 발생한다")
    void classifyCorePostWithNullResponse() {

        // given
        stubOutputText("null");

        // when && then
        assertInvalidResponse();
    }


    @ParameterizedTest
    @NullSource
    @ValueSource(longs = {0L, -1L, 999L})
    @DisplayName("응답의 게시물 ID가 유효하지 않거나 요청과 다르면 예외가 발생한다")
    void classifyCorePostWithInvalidResponsePostId(Long postId) {

        // given
        stubOutputText("""
                {
                    "postId": %s,
                    "teamNames": [],
                    "playerInfos": []
                }
                """.formatted(postId));

        // when && then
        assertInvalidResponse();
    }


    @Test
    @DisplayName("팀 목록이 null이면 예외가 발생한다")
    void classifyCorePostWithNullTeamNames() {

        // given
        stubOutputText("""
                {
                    "postId": 100,
                    "teamNames": null,
                    "playerInfos": []
                }
                """);

        // when && then
        assertInvalidResponse();
    }


    @Test
    @DisplayName("선수 목록이 null이면 예외가 발생한다")
    void classifyCorePostWithNullPlayerInfos() {

        // given
        stubOutputText("""
                {
                    "postId": 100,
                    "teamNames": [],
                    "playerInfos": null
                }
                """);

        // when && then
        assertInvalidResponse();
    }


    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   ", "null", "NULL", " null "})
    @DisplayName("팀 목록에 유효하지 않은 이름이 존재하면 예외가 발생한다")
    void classifyCorePostWithInvalidTeamName(String teamName) {

        // given
        stubOutputText("""
                {
                    "postId": 100,
                    "teamNames": ["Arsenal", %s],
                    "playerInfos": []
                }
                """.formatted(toJson(teamName)));

        // when && then
        assertInvalidResponse();
    }


    @Test
    @DisplayName("선수 목록 내부에 null 객체가 존재하면 예외가 발생한다")
    void classifyCorePostWithNullPlayerInfo() {

        // given
        stubOutputText("""
                {
                    "postId": 100,
                    "teamNames": ["Arsenal"],
                    "playerInfos": [null]
                }
                """);

        // when && then
        assertInvalidResponse();
    }


    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   ", "null", "NULL", " null "})
    @DisplayName("선수 이름이 유효하지 않으면 예외가 발생한다")
    void classifyCorePostWithInvalidPlayerName(String playerName) {

        // given
        stubOutputText("""
                {
                    "postId": 100,
                    "teamNames": ["Arsenal"],
                    "playerInfos": [
                        {
                            "playerName": %s,
                            "teamName": "Arsenal"
                        }
                    ]
                }
                """.formatted(toJson(playerName)));

        // when && then
        assertInvalidResponse();
    }


    @ParameterizedTest
    @ValueSource(strings = {"", "   ", "null", "NULL", " null "})
    @DisplayName("선수의 소속 팀 이름이 유효하지 않으면 예외가 발생한다")
    void classifyCorePostWithInvalidPlayerTeamName(String teamName) {

        // given
        stubOutputText("""
                {
                    "postId": 100,
                    "teamNames": ["Arsenal"],
                    "playerInfos": [
                        {
                            "playerName": "Declan Rice",
                            "teamName": %s
                        }
                    ]
                }
                """.formatted(toJson(teamName)));

        // when && then
        assertInvalidResponse();
    }


    // =========================================================
    // Response Sanitization
    // =========================================================

    @Test
    @DisplayName("중복된 팀 이름을 제거한다")
    void classifyCorePostRemoveDuplicateTeamNames() {

        // given
        stubOutputText("""
                {
                    "postId": 100,
                    "teamNames": [
                        "Arsenal",
                        "Arsenal",
                        "Chelsea"
                    ],
                    "playerInfos": []
                }
                """);

        // when
        CorePostClassificationResponse result =
                openAiClient.classifyCorePost(createRequest());

        // then
        assertThat(result.teamNames())
                .containsExactly("Arsenal", "Chelsea");

        verifyApiRequest();
    }


    @Test
    @DisplayName("중복된 선수 정보를 제거한다")
    void classifyCorePostRemoveDuplicatePlayerInfos() {

        // given
        stubOutputText("""
                {
                    "postId": 100,
                    "teamNames": [],
                    "playerInfos": [
                        {
                            "playerName": "Declan Rice",
                            "teamName": "Arsenal"
                        },
                        {
                            "playerName": "Declan Rice",
                            "teamName": "Arsenal"
                        }
                    ]
                }
                """);

        // when
        CorePostClassificationResponse result =
                openAiClient.classifyCorePost(createRequest());

        // then
        assertThat(result.playerInfos())
                .containsExactly(
                        new PlayerInfo("Declan Rice", "Arsenal")
                );

        verifyApiRequest();
    }


    @Test
    @DisplayName("팀 이름의 앞뒤 공백을 제거한다")
    void classifyCorePostStripTeamNames() {

        // given
        stubOutputText("""
                {
                    "postId": 100,
                    "teamNames": [
                        " Arsenal ",
                        " Chelsea "
                    ],
                    "playerInfos": []
                }
                """);

        // when
        CorePostClassificationResponse result =
                openAiClient.classifyCorePost(createRequest());

        // then
        assertThat(result.teamNames())
                .containsExactly("Arsenal", "Chelsea");

        verifyApiRequest();
    }


    @Test
    @DisplayName("선수 이름과 소속 팀 이름의 앞뒤 공백을 제거한다")
    void classifyCorePostStripPlayerInfos() {

        // given
        stubOutputText("""
                {
                    "postId": 100,
                    "teamNames": [],
                    "playerInfos": [
                        {
                            "playerName": " Declan Rice ",
                            "teamName": " Arsenal "
                        },
                        {
                            "playerName": " Alexander Isak ",
                            "teamName": null
                        }
                    ]
                }
                """);

        // when
        CorePostClassificationResponse result =
                openAiClient.classifyCorePost(createRequest());

        // then
        assertThat(result.playerInfos())
                .containsExactly(
                        new PlayerInfo("Declan Rice", "Arsenal"),
                        new PlayerInfo("Alexander Isak", null)
                );

        verifyApiRequest();
    }


    @Test
    @DisplayName("앞뒤 공백을 제거한 이후 중복 데이터를 제거한다")
    void classifyCorePostStripAndRemoveDuplicates() {

        // given
        stubOutputText("""
                {
                    "postId": 100,
                    "teamNames": [
                        " Arsenal ",
                        "Arsenal"
                    ],
                    "playerInfos": [
                        {
                            "playerName": " Declan Rice ",
                            "teamName": " Arsenal "
                        },
                        {
                            "playerName": "Declan Rice",
                            "teamName": "Arsenal"
                        }
                    ]
                }
                """);

        // when
        CorePostClassificationResponse result =
                openAiClient.classifyCorePost(createRequest());

        // then
        assertThat(result.teamNames())
                .containsExactly("Arsenal");

        assertThat(result.playerInfos())
                .containsExactly(
                        new PlayerInfo("Declan Rice", "Arsenal")
                );

        verifyApiRequest();
    }


    @Test
    @DisplayName("선수 이름이 같아도 소속 팀이 다르면 모든 정보를 유지한다")
    void classifyCorePostWithSamePlayerNameAndDifferentTeams() {

        // given
        stubOutputText("""
                {
                    "postId": 100,
                    "teamNames": [],
                    "playerInfos": [
                        {
                            "playerName": "Joao Pedro",
                            "teamName": "Chelsea"
                        },
                        {
                            "playerName": "Joao Pedro",
                            "teamName": "Hull City"
                        },
                        {
                            "playerName": "Joao Pedro",
                            "teamName": null
                        }
                    ]
                }
                """);

        // when
        CorePostClassificationResponse result =
                openAiClient.classifyCorePost(createRequest());

        // then
        assertThat(result.playerInfos())
                .containsExactly(
                        new PlayerInfo("Joao Pedro", "Chelsea"),
                        new PlayerInfo("Joao Pedro", "Hull City"),
                        new PlayerInfo("Joao Pedro", null)
                );

        verifyApiRequest();
    }


    // =========================================================
    // External API Communication
    // =========================================================

    @Test
    @DisplayName("OpenAI API에 올바른 분류 요청 데이터를 전달한다")
    void classifyCorePostWithCorrectRequestBody() {

        // given
        stubOutputText("""
                {
                    "postId": 100,
                    "teamNames": [],
                    "playerInfos": []
                }
                """);

        // when
        openAiClient.classifyCorePost(createRequest());

        // then
        verifyApiRequest();

        var requests = wireMock.findAll(
                postRequestedFor(urlEqualTo(API_PATH))
        );

        assertThat(requests).hasSize(1);

        JsonNode requestBody = objectMapper.readTree(
                requests.getFirst().getBodyAsString()
        );

        assertThat(requestBody.path("model").asText())
                .isEqualTo(MODEL);

        assertThat(requestBody.path("instructions").asText())
                .contains(
                        "teamNames",
                        "playerInfos",
                        "playerName",
                        "teamName"
                );

        assertThat(requestBody.path("input").isTextual()).isTrue();

        JsonNode input = objectMapper.readTree(
                requestBody.path("input").asText()
        );

        assertThat(input.path("postId").asLong())
                .isEqualTo(POST_ID);

        assertThat(input.path("content").asText())
                .isEqualTo(CONTENT);
    }


    @Test
    @DisplayName("OpenAI API가 오류 상태 코드를 반환하면 예외가 발생한다")
    void classifyCorePostWithApiError() {

        // given
        int statusCode = 500;


        wireMock.stubFor(
                post(urlEqualTo(API_PATH))
                        .willReturn(
                                aResponse()
                                        .withStatus(statusCode)
                                        .withHeader(
                                                "Content-Type",
                                                "application/json"
                                        )
                                        .withBody("""
                                                {
                                                    "error": {
                                                        "message": "API Error"
                                                    }
                                                }
                                                """)
                        )
        );

        // when && then
        assertThatThrownBy(() ->
                openAiClient.classifyCorePost(createRequest())
        ).isInstanceOf(OpenAiApiException.class);

        verifyApiRequest();
    }


    @Test
    @DisplayName("OpenAI 응답에 output_text가 존재하지 않으면 예외가 발생한다")
    void classifyCorePostWithoutOutputText() {

        // given
        wireMock.stubFor(
                post(urlEqualTo(API_PATH))
                        .willReturn(okJson("""
                                {
                                    "output": [
                                        {
                                            "type": "message",
                                            "content": []
                                        }
                                    ]
                                }
                                """))
        );

        // when && then
        assertThatThrownBy(() ->
                openAiClient.classifyCorePost(createRequest())
        ).isInstanceOf(OpenAiApiException.class);

        verifyApiRequest();
    }


    @Test
    @DisplayName("분류 응답이 올바른 JSON 형식이 아니면 예외가 발생한다")
    void classifyCorePostWithInvalidJson() {

        // given
        stubOutputText("invalid-json-response");

        // when && then
        assertThatThrownBy(() ->
                openAiClient.classifyCorePost(createRequest())
        ).isInstanceOf(OpenAiApiException.class);

        verifyApiRequest();
    }


    // =========================================================
    // Helper Methods
    // =========================================================

    private CorePostClassificationRequest createRequest() {
        return new CorePostClassificationRequest(
                POST_ID,
                CONTENT
        );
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

        wireMock.stubFor(
                post(urlEqualTo(API_PATH))
                        .willReturn(
                                okJson(toJson(response))
                        )
        );
    }


    private String toJson(Object value) {
        return objectMapper.writeValueAsString(value);
    }


    private void assertInvalidResponse() {

        assertThatThrownBy(() ->
                openAiClient.classifyCorePost(createRequest())
        ).isInstanceOf(
                InvalidClassificationPostResponseException.class
        );

        verifyApiRequest();
    }


    private void verifyApiRequest() {
        wireMock.verify(
                1,
                postRequestedFor(urlEqualTo(API_PATH))
        );
    }


    private void verifyNoApiRequest() {
        wireMock.verify(
                0,
                postRequestedFor(urlEqualTo(API_PATH))
        );
    }
}