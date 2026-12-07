package com.dhoon.transfertracker.external.football.client;

import com.dhoon.transfertracker.external.football.dto.response.ApiFootballTeamPlayerResponse;
import com.dhoon.transfertracker.external.football.exception.ApiFootballResponseException;
import com.dhoon.transfertracker.external.football.exception.InvalidApiFootballResponseException;
import com.dhoon.transfertracker.etc.monitoring.ExternalApiMetrics;
import org.junit.jupiter.api.AfterEach;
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

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

@ExtendWith(MockitoExtension.class)
class ApiFootballTeamPlayerClientTest {

    private static final Long TEAM_API_ID = 42L;

    private static final String REQUEST_URL =
            "https://football.test/players/squads?team=42";

    private static final String VALID_TEAM = """
            {
                "id": 42,
                "name": "Arsenal",
                "logo": "team-logo"
            }
            """;

    private static final String VALID_PLAYERS = """
            [
                {
                    "id": 100,
                    "name": "Saka"
                },
                {
                    "id": 200,
                    "name": "Rice"
                }
            ]
            """;

    private MockRestServiceServer mockServer;

    private ApiFootballHttpClient apiFootballHttpClient;

    @Mock
    private ObjectProvider<ExternalApiMetrics>
            externalApiMetricsProvider;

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

    @AfterEach
    void verifyMockServer() {
        mockServer.verify();
    }


    // =========================================
    // 정상 응답
    // =========================================

    @ParameterizedTest
    @ValueSource(strings = {"[]", "{}"})
    @DisplayName("정상적인 선수단 응답을 ResponseItem으로 반환한다")
    void callExternalTeamSquadApi_success(String errors) {

        // given
        String responseBody = """
                {
                    "get": "players/squads",
                    "parameters": {
                        "team": "42"
                    },
                    "errors": %s,
                    "results": 1,
                    "paging": {
                        "current": 1,
                        "total": 1
                    },
                    "response": [
                        {
                            "team": {
                                "id": 42,
                                "name": "Arsenal",
                                "logo": "team-logo"
                            },
                            "players": [
                                {
                                    "id": 100,
                                    "name": "Saka",
                                    "age": 25,
                                    "number": 7,
                                    "position": "Attacker",
                                    "photo": "saka-photo"
                                },
                                {
                                    "id": 200,
                                    "name": "Rice",
                                    "age": 27,
                                    "number": 41,
                                    "position": "Midfielder",
                                    "photo": "rice-photo"
                                }
                            ]
                        }
                    ]
                }
                """.formatted(errors);

        mockResponse(responseBody);

        // when
        ApiFootballTeamPlayerResponse.ResponseItem response =
                apiFootballHttpClient.callExternalTeamSquadApi(TEAM_API_ID);

        // then
        assertThat(response.team()).isEqualTo(
                new ApiFootballTeamPlayerResponse.TeamData(
                        42L,
                        "Arsenal",
                        "team-logo"
                )
        );

        assertThat(response.players()).containsExactly(
                new ApiFootballTeamPlayerResponse.PlayerData(
                        100L,
                        "Saka",
                        25,
                        7,
                        "Attacker",
                        "saka-photo"
                ),
                new ApiFootballTeamPlayerResponse.PlayerData(
                        200L,
                        "Rice",
                        27,
                        41,
                        "Midfielder",
                        "rice-photo"
                )
        );
    }


    @Test
    @DisplayName("선수가 한 명인 선수단도 정상적으로 반환한다")
    void callExternalTeamSquadApi_singlePlayer() {

        // given
        String players = """
                [
                    {
                        "id": 100,
                        "name": "Saka"
                    }
                ]
                """;

        mockResponse(createResponse(
                "[]",
                VALID_TEAM,
                players
        ));

        // when
        ApiFootballTeamPlayerResponse.ResponseItem response =
                apiFootballHttpClient.callExternalTeamSquadApi(TEAM_API_ID);

        // then
        assertThat(response.players()).hasSize(1);

        assertThat(response.players().getFirst().id())
                .isEqualTo(100L);
    }


    @Test
    @DisplayName("선택 필드가 null이어도 정상적으로 반환한다")
    void callExternalTeamSquadApi_nullableFields() {

        // given
        String team = """
                {
                    "id": 42,
                    "name": "Arsenal",
                    "logo": null
                }
                """;

        String players = """
                [
                    {
                        "id": 100,
                        "name": "Saka",
                        "age": null,
                        "number": null,
                        "position": null,
                        "photo": null
                    }
                ]
                """;

        mockResponse(createResponse(
                "[]",
                team,
                players
        ));

        // when
        ApiFootballTeamPlayerResponse.ResponseItem response =
                apiFootballHttpClient.callExternalTeamSquadApi(TEAM_API_ID);

        // then
        assertThat(response.team().logo()).isNull();

        assertThat(response.players()).containsExactly(
                new ApiFootballTeamPlayerResponse.PlayerData(
                        100L,
                        "Saka",
                        null,
                        null,
                        null,
                        null
                )
        );
    }


    @Test
    @DisplayName("선택 필드가 누락되어도 정상적으로 반환한다")
    void callExternalTeamSquadApi_missingOptionalFields() {

        // given
        String team = """
                {
                    "id": 42,
                    "name": "Arsenal"
                }
                """;

        mockResponse(createResponse(
                "[]",
                team,
                VALID_PLAYERS
        ));

        // when
        ApiFootballTeamPlayerResponse.ResponseItem response =
                apiFootballHttpClient.callExternalTeamSquadApi(TEAM_API_ID);

        // then
        assertThat(response.team().logo()).isNull();

        assertThat(response.players()).containsExactly(
                new ApiFootballTeamPlayerResponse.PlayerData(
                        100L, "Saka", null, null, null, null
                ),
                new ApiFootballTeamPlayerResponse.PlayerData(
                        200L, "Rice", null, null, null, null
                )
        );
    }


    // =========================================
    // API errors 검증
    // =========================================

    @ParameterizedTest
    @ValueSource(strings = {
            "[\"Request limit reached\"]",
            "{\"requests\":\"Request limit reached\"}"
    })
    @DisplayName("API 오류가 존재하면 ApiFootballResponseException이 발생한다")
    void callExternalTeamSquadApi_apiError(String errors) {

        // given
        mockResponse(createResponse(
                errors,
                VALID_TEAM,
                VALID_PLAYERS
        ));

        // when & then
        assertThatThrownBy(() ->
                apiFootballHttpClient.callExternalTeamSquadApi(TEAM_API_ID))
                .isInstanceOf(ApiFootballResponseException.class);
    }


    @ParameterizedTest
    @ValueSource(strings = {
            "null",
            "123",
            "true",
            "\"invalid\""
    })
    @DisplayName("errors 필드의 형식이 올바르지 않으면 예외가 발생한다")
    void callExternalTeamSquadApi_invalidErrors(String errors) {

        // given
        mockResponse(createResponse(
                errors,
                VALID_TEAM,
                VALID_PLAYERS
        ));

        // when & then
        assertInvalidResponse();
    }


    @Test
    @DisplayName("errors 필드가 누락되면 예외가 발생한다")
    void callExternalTeamSquadApi_missingErrors() {

        // given
        String responseBody = """
                {
                    "response": [
                        {
                            "team": %s,
                            "players": %s
                        }
                    ]
                }
                """.formatted(VALID_TEAM, VALID_PLAYERS);

        mockResponse(responseBody);

        // when & then
        assertInvalidResponse();
    }


    // =========================================
    // 응답 Body 검증
    // =========================================

    @Test
    @DisplayName("응답 Body가 없으면 예외가 발생한다")
    void callExternalTeamSquadApi_emptyBody() {

        // given
        mockServer.expect(requestTo(REQUEST_URL))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess());

        // when & then
        assertInvalidResponse();
    }


    @Test
    @DisplayName("외부 API에서 HTTP 500이 발생하면 예외가 전파된다")
    void callExternalTeamSquadApi_serverError() {

        // given
        mockServer.expect(requestTo(REQUEST_URL))
                .andExpect(method(HttpMethod.GET))
                .andRespond(
                        withStatus(HttpStatus.INTERNAL_SERVER_ERROR)
                );

        // when & then
        assertThatThrownBy(() ->
                apiFootballHttpClient.callExternalTeamSquadApi(TEAM_API_ID))
                .isInstanceOf(HttpServerErrorException.class);
    }


    // =========================================
    // response 배열 검증
    // =========================================

    @ParameterizedTest
    @ValueSource(strings = {
            "null",
            "[]",
            "[{}, {}]"
    })
    @DisplayName("response 배열이 null이거나 크기가 1이 아니면 예외가 발생한다")
    void callExternalTeamSquadApi_invalidResponse(String response) {

        // given
        mockResponse("""
                {
                    "errors": [],
                    "response": %s
                }
                """.formatted(response));

        // when & then
        assertInvalidResponse();
    }


    @Test
    @DisplayName("response 필드가 누락되면 예외가 발생한다")
    void callExternalTeamSquadApi_missingResponse() {

        // given
        mockResponse("""
                {
                    "errors": [],
                    "results": 1
                }
                """);

        // when & then
        assertInvalidResponse();
    }


    @Test
    @DisplayName("ResponseItem이 null이면 예외가 발생한다")
    void callExternalTeamSquadApi_nullResponseItem() {

        // given
        mockResponse("""
                {
                    "errors": [],
                    "response": [null]
                }
                """);

        // when & then
        assertInvalidResponse();
    }


    // =========================================
    // TeamData 검증
    // =========================================

    @Test
    @DisplayName("TeamData가 null이면 예외가 발생한다")
    void callExternalTeamSquadApi_nullTeam() {

        // given
        mockResponse(createResponse(
                "[]",
                "null",
                VALID_PLAYERS
        ));

        // when & then
        assertInvalidResponse();
    }


    @Test
    @DisplayName("team 필드가 누락되면 예외가 발생한다")
    void callExternalTeamSquadApi_missingTeam() {

        // given
        mockResponse("""
                {
                    "errors": [],
                    "response": [
                        {
                            "players": %s
                        }
                    ]
                }
                """.formatted(VALID_PLAYERS));

        // when & then
        assertInvalidResponse();
    }


    @ParameterizedTest
    @ValueSource(strings = {
            "null",
            "0",
            "-1",
            "999"
    })
    @DisplayName("팀 ID가 유효하지 않거나 요청 ID와 다르면 예외가 발생한다")
    void callExternalTeamSquadApi_invalidTeamId(String teamId) {

        // given
        String team = """
                {
                    "id": %s,
                    "name": "Arsenal"
                }
                """.formatted(teamId);

        mockResponse(createResponse(
                "[]",
                team,
                VALID_PLAYERS
        ));

        // when & then
        assertInvalidResponse();
    }


    @ParameterizedTest
    @ValueSource(strings = {
            "null",
            "\"\"",
            "\"   \"",
            "\"null\"",
            "\" NULL \""
    })
    @DisplayName("팀 이름이 유효하지 않으면 예외가 발생한다")
    void callExternalTeamSquadApi_invalidTeamName(String teamName) {

        // given
        String team = """
                {
                    "id": 42,
                    "name": %s
                }
                """.formatted(teamName);

        mockResponse(createResponse(
                "[]",
                team,
                VALID_PLAYERS
        ));

        // when & then
        assertInvalidResponse();
    }


    @ParameterizedTest
    @ValueSource(strings = {
            "{\"name\":\"Arsenal\"}",
            "{\"id\":42}",
            "{}"
    })
    @DisplayName("팀의 필수 데이터가 누락되면 예외가 발생한다")
    void callExternalTeamSquadApi_missingTeamFields(String team) {

        // given
        mockResponse(createResponse(
                "[]",
                team,
                VALID_PLAYERS
        ));

        // when & then
        assertInvalidResponse();
    }


    // =========================================
    // Player 목록 검증
    // =========================================

    @ParameterizedTest
    @ValueSource(strings = {
            "null",
            "[]"
    })
    @DisplayName("선수 목록이 null이거나 비어 있으면 예외가 발생한다")
    void callExternalTeamSquadApi_invalidPlayers(String players) {

        // given
        mockResponse(createResponse(
                "[]",
                VALID_TEAM,
                players
        ));

        // when & then
        assertInvalidResponse();
    }


    @Test
    @DisplayName("players 필드가 누락되면 예외가 발생한다")
    void callExternalTeamSquadApi_missingPlayers() {

        // given
        mockResponse("""
                {
                    "errors": [],
                    "response": [
                        {
                            "team": %s
                        }
                    ]
                }
                """.formatted(VALID_TEAM));

        // when & then
        assertInvalidResponse();
    }


    @Test
    @DisplayName("선수 목록에 null 객체가 포함되면 예외가 발생한다")
    void callExternalTeamSquadApi_nullPlayer() {

        // given
        String players = """
                [
                    {
                        "id": 100,
                        "name": "Saka"
                    },
                    null
                ]
                """;

        mockResponse(createResponse(
                "[]",
                VALID_TEAM,
                players
        ));

        // when & then
        assertInvalidResponse();
    }


    // =========================================
    // PlayerData 필드 검증
    // =========================================

    @ParameterizedTest
    @ValueSource(strings = {
            "null",
            "0",
            "-1"
    })
    @DisplayName("선수 ID가 유효하지 않으면 전체 응답을 거부한다")
    void callExternalTeamSquadApi_invalidPlayerId(String playerId) {

        // given
        String players = """
                [
                    {
                        "id": 100,
                        "name": "Saka"
                    },
                    {
                        "id": %s,
                        "name": "Rice"
                    }
                ]
                """.formatted(playerId);

        mockResponse(createResponse(
                "[]",
                VALID_TEAM,
                players
        ));

        // when & then
        assertInvalidResponse();
    }


    @ParameterizedTest
    @ValueSource(strings = {
            "null",
            "\"\"",
            "\"   \"",
            "\"null\"",
            "\" NULL \""
    })
    @DisplayName("선수 이름이 유효하지 않으면 전체 응답을 거부한다")
    void callExternalTeamSquadApi_invalidPlayerName(String playerName) {

        // given
        String players = """
                [
                    {
                        "id": 100,
                        "name": "Saka"
                    },
                    {
                        "id": 200,
                        "name": %s
                    }
                ]
                """.formatted(playerName);

        mockResponse(createResponse(
                "[]",
                VALID_TEAM,
                players
        ));

        // when & then
        assertInvalidResponse();
    }


    @ParameterizedTest
    @ValueSource(strings = {
            "{\"name\":\"Rice\"}",
            "{\"id\":200}",
            "{}"
    })
    @DisplayName("선수의 필수 필드가 누락되면 예외가 발생한다")
    void callExternalTeamSquadApi_missingPlayerFields(String player) {

        // given
        String players = """
                [
                    {
                        "id": 100,
                        "name": "Saka"
                    },
                    %s
                ]
                """.formatted(player);

        mockResponse(createResponse(
                "[]",
                VALID_TEAM,
                players
        ));

        // when & then
        assertInvalidResponse();
    }


    // =========================================
    // 선수 ID 중복 검증
    // =========================================

    @ParameterizedTest
    @ValueSource(strings = {
            "Saka",
            "Different Player"
    })
    @DisplayName("선수 이름과 관계없이 선수 ID가 중복되면 예외가 발생한다")
    void callExternalTeamSquadApi_duplicatePlayerId(String playerName) {

        // given
        String players = """
                [
                    {
                        "id": 100,
                        "name": "Saka"
                    },
                    {
                        "id": 200,
                        "name": "Rice"
                    },
                    {
                        "id": 100,
                        "name": "%s"
                    }
                ]
                """.formatted(playerName);

        mockResponse(createResponse(
                "[]",
                VALID_TEAM,
                players
        ));

        // when & then
        assertInvalidResponse();
    }


    @Test
    @DisplayName("선수 이름이 동일하더라도 ID가 다르면 정상적으로 반환한다")
    void callExternalTeamSquadApi_sameNameDifferentId() {

        // given
        String players = """
                [
                    {
                        "id": 100,
                        "name": "Kim"
                    },
                    {
                        "id": 200,
                        "name": "Kim"
                    }
                ]
                """;

        mockResponse(createResponse(
                "[]",
                VALID_TEAM,
                players
        ));

        // when
        ApiFootballTeamPlayerResponse.ResponseItem response =
                apiFootballHttpClient.callExternalTeamSquadApi(TEAM_API_ID);

        // then
        assertThat(response.players())
                .extracting(ApiFootballTeamPlayerResponse.PlayerData::id)
                .containsExactly(100L, 200L);
    }


    // =========================================
    // Test Helper
    // =========================================

    private String createResponse(
            String errors,
            String team,
            String players
    ) {
        return """
                {
                    "errors": %s,
                    "results": 1,
                    "response": [
                        {
                            "team": %s,
                            "players": %s
                        }
                    ]
                }
                """.formatted(errors, team, players);
    }


    private void mockResponse(String responseBody) {
        mockServer.expect(requestTo(REQUEST_URL))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess(
                        responseBody,
                        MediaType.APPLICATION_JSON
                ));
    }


    private void assertInvalidResponse() {
        assertThatThrownBy(() ->
                apiFootballHttpClient.callExternalTeamSquadApi(TEAM_API_ID))
                .isInstanceOf(InvalidApiFootballResponseException.class);
    }
}