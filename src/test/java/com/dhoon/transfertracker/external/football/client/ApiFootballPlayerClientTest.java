package com.dhoon.transfertracker.external.football.client;

import com.dhoon.transfertracker.external.football.dto.response.ApiFootballPlayerResponse;
import com.dhoon.transfertracker.external.football.exception.ApiFootballResponseException;
import com.dhoon.transfertracker.external.football.exception.InvalidApiFootballResponseException;
import com.dhoon.transfertracker.etc.monitoring.ExternalApiMetrics;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.RestClient;

import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;

@ExtendWith(MockitoExtension.class)
class ApiFootballPlayerClientTest {

    private static final Long PLAYER_API_ID = 1485L;

    private static final String REQUEST_URL =
            "https://football.test/players/profiles?player=1485";

    private MockRestServiceServer mockServer;

    private ApiFootballHttpClient apiFootballHttpClient;

    @Mock
    private ObjectProvider<ExternalApiMetrics> externalApiMetricsProvider;


    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder()
                .baseUrl("https://football.test");

        mockServer = MockRestServiceServer.bindTo(builder).build();

        apiFootballHttpClient = new ApiFootballHttpClient(
                builder.build(),
                externalApiMetricsProvider
        );
    }


    // =========================================
    // 정상 응답
    // =========================================

    @ParameterizedTest
    @ValueSource(strings = {"[]", "{}"})
    @DisplayName("외부 선수 API를 호출하면 선수 정보를 반환한다")
    void callExternalPlayerApi_success(String errors) {

        // given
        String responseBody = """
                {
                    "get": "players/profiles",
                    "errors": %s,
                    "results": 1,
                    "response": [
                        {
                            "player": {
                                "id": 1485,
                                "name": "Bruno Fernandes",
                                "firstname": "Bruno",
                                "lastname": "Fernandes",
                                "age": 32,
                                "nationality": "Portugal",
                                "photo": "photo-url"
                            }
                        }
                    ]
                }
                """.formatted(errors);

        mockPlayerResponse(responseBody);

        // when
        ApiFootballPlayerResponse.PlayerData response =
                apiFootballHttpClient.callExternalPlayerApi(PLAYER_API_ID);

        // then
        assertThat(response.id()).isEqualTo(PLAYER_API_ID);
        assertThat(response.name()).isEqualTo("Bruno Fernandes");

        mockServer.verify();
    }


    // =========================================
    // 외부 API 오류
    // =========================================

    @ParameterizedTest
    @ValueSource(strings = {
            "[\"Request limit reached\"]",
            "{\"requests\":\"Request limit reached\"}"
    })
    @DisplayName("정상적인 선수 데이터가 있어도 API 오류가 존재하면 예외가 발생한다")
    void callExternalPlayerApi_errorResponse(String errors) {

        // given
        String responseBody = createResponseBody(
                errors,
                """
                [
                    {
                        "player": {
                            "id": 1485,
                            "name": "Bruno Fernandes"
                        }
                    }
                ]
                """
        );

        mockPlayerResponse(responseBody);

        // when & then
        assertThatThrownBy(() ->
                apiFootballHttpClient.callExternalPlayerApi(PLAYER_API_ID))
                .isInstanceOf(ApiFootballResponseException.class);

        mockServer.verify();
    }


    @ParameterizedTest
    @ValueSource(strings = {
            "null",
            "123",
            "true",
            "\"invalid\""
    })
    @DisplayName("errors 필드의 구조가 올바르지 않으면 예외가 발생한다")
    void callExternalPlayerApi_invalidErrors(String errors) {

        // given
        String responseBody = createResponseBody(
                errors,
                """
                [
                    {
                        "player": {
                            "id": 1485,
                            "name": "Bruno Fernandes"
                        }
                    }
                ]
                """
        );

        mockPlayerResponse(responseBody);

        // when & then
        assertInvalidResponse();
    }


    // =========================================
    // 응답 Body 검증
    // =========================================

    @Test
    @DisplayName("외부 API 응답 Body가 존재하지 않으면 예외가 발생한다")
    void callExternalPlayerApi_emptyBody() {

        // given
        mockServer.expect(requestTo(REQUEST_URL))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess());

        // when & then
        assertInvalidResponse();
    }


    // =========================================
    // response 배열 검증
    // =========================================

    @ParameterizedTest
    @ValueSource(strings = {
            "null",
            "[]",
            """
            [
                {
                    "player": {
                        "id": 1485,
                        "name": "Bruno Fernandes"
                    }
                },
                {
                    "player": {
                        "id": 2000,
                        "name": "Mohamed Salah"
                    }
                }
            ]
            """
    })
    @DisplayName("단일 선수 조회의 response 배열이 유효하지 않으면 예외가 발생한다")
    void callExternalPlayerApi_invalidResponse(String response) {

        // given
        mockPlayerResponse(
                createResponseBody("[]", response)
        );

        // when & then
        assertInvalidResponse();
    }


    @Test
    @DisplayName("response 필드가 누락되면 예외가 발생한다")
    void callExternalPlayerApi_missingResponse() {

        // given
        String responseBody = """
                {
                    "errors": [],
                    "results": 1
                }
                """;

        mockPlayerResponse(responseBody);

        // when & then
        assertInvalidResponse();
    }


    // =========================================
    // Player 객체 검증
    // =========================================

    @ParameterizedTest
    @ValueSource(strings = {
            "[null]",
            "[{}]",
            "[{\"player\":null}]"
    })
    @DisplayName("response 내부의 선수 객체가 유효하지 않으면 예외가 발생한다")
    void callExternalPlayerApi_invalidPlayerObject(String response) {

        // given
        mockPlayerResponse(
                createResponseBody("[]", response)
        );

        // when & then
        assertInvalidResponse();
    }


    // =========================================
    // 선수 ID 검증
    // =========================================

    @ParameterizedTest
    @ValueSource(strings = {
            "null",
            "0",
            "-1"
    })
    @DisplayName("응답의 선수 ID가 null이거나 0 이하이면 예외가 발생한다")
    void callExternalPlayerApi_invalidPlayerId(String playerId) {

        // given
        String responseBody = createPlayerResponse(
                playerId,
                "\"Bruno Fernandes\""
        );

        mockPlayerResponse(responseBody);

        // when & then
        assertInvalidResponse();
    }


    @Test
    @DisplayName("요청한 선수 ID와 응답 선수 ID가 일치하지 않으면 예외가 발생한다")
    void callExternalPlayerApi_mismatchedPlayerId() {

        // given
        String responseBody = createPlayerResponse(
                "2000",
                "\"Mohamed Salah\""
        );

        mockPlayerResponse(responseBody);

        // when & then
        assertInvalidResponse();
    }


    // =========================================
    // 선수 이름 검증
    // =========================================

    @ParameterizedTest
    @ValueSource(strings = {
            "null",
            "\"\"",
            "\"   \"",
            "\"null\"",
            "\"NULL\"",
            "\" null \""
    })
    @DisplayName("응답의 선수 이름이 유효하지 않으면 예외가 발생한다")
    void callExternalPlayerApi_invalidPlayerName(String playerName) {

        // given
        String responseBody = createPlayerResponse(
                "1485",
                playerName
        );

        mockPlayerResponse(responseBody);

        // when & then
        assertInvalidResponse();
    }


    @ParameterizedTest
    @ValueSource(strings = {
            "{\"player\":{\"name\":\"Bruno Fernandes\"}}",
            "{\"player\":{\"id\":1485}}"
    })
    @DisplayName("선수의 필수 데이터가 누락되면 예외가 발생한다")
    void callExternalPlayerApi_missingPlayerField(String item) {

        // given
        mockPlayerResponse(
                createResponseBody("[]", "[" + item + "]")
        );

        // when & then
        assertInvalidResponse();
    }


    // =========================================
    // HTTP 오류
    // =========================================

    @Test
    @DisplayName("외부 API에서 HTTP 500 오류가 발생하면 예외를 전파한다")
    void callExternalPlayerApi_httpFailure() {

        // given
        mockServer.expect(requestTo(REQUEST_URL))
                .andExpect(method(HttpMethod.GET))
                .andRespond(
                        withStatus(HttpStatus.INTERNAL_SERVER_ERROR)
                );

        // when & then
        assertThatThrownBy(() ->
                apiFootballHttpClient.callExternalPlayerApi(PLAYER_API_ID))
                .isInstanceOf(HttpServerErrorException.class);

        mockServer.verify();
    }


    // =========================================
    // 공통 메서드
    // =========================================

    private void mockPlayerResponse(String responseBody) {

        mockServer.expect(requestTo(REQUEST_URL))
                .andExpect(method(HttpMethod.GET))
                .andRespond(
                        withSuccess(
                                responseBody,
                                MediaType.APPLICATION_JSON
                        )
                );
    }


    private void assertInvalidResponse() {

        assertThatThrownBy(() ->
                apiFootballHttpClient.callExternalPlayerApi(PLAYER_API_ID))
                .isInstanceOf(InvalidApiFootballResponseException.class);

        mockServer.verify();
    }


    private String createResponseBody(
            String errors,
            String response
    ) {

        return """
                {
                    "errors": %s,
                    "response": %s
                }
                """.formatted(errors, response);
    }


    private String createPlayerResponse(
            String playerId,
            String playerName
    ) {

        return createResponseBody(
                "[]",
                """
                [
                    {
                        "player": {
                            "id": %s,
                            "name": %s
                        }
                    }
                ]
                """.formatted(playerId, playerName)
        );
    }
}