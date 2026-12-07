package com.dhoon.transfertracker.external.football.client;

import com.dhoon.transfertracker.external.football.dto.response.ApiFootballTeamResponse;
import com.dhoon.transfertracker.external.football.exception.ApiFootballResponseException;
import com.dhoon.transfertracker.external.football.exception.InvalidApiFootballResponseException;
import com.dhoon.transfertracker.internal.team.domain.LeagueCode;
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

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

@ExtendWith(MockitoExtension.class)
class ApiFootballTeamClientTest {

    private static final Long TEAM_API_ID = 123L;

    private static final String REQUEST_URL =
            "https://football.test/teams?id=123";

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
    @DisplayName("외부 팀 API를 호출하면 팀 정보를 DTO로 반환한다.")
    void callExternalTeamApi_success(String errors) {
        // given
        String responseBody = """
                {
                    "get": "teams",
                    "errors": %s,
                    "results": 1,
                    "response": [
                        {
                            "team": {
                                "id": 123,
                                "name": "testTeam",
                                "country": "England",
                                "national": false,
                                "logo": "logo-url"
                            },
                            "venue": {}
                        }
                    ]
                }
                """.formatted(errors);

        mockTeamResponse(responseBody);

        // when
        ApiFootballTeamResponse.TeamData response =
                apiFootballHttpClient.callExternalTeamApi(TEAM_API_ID);

        // then
        assertThat(response.id()).isEqualTo(123L);
        assertThat(response.name()).isEqualTo("testTeam");
        assertThat(response.country()).isEqualTo("England");
        assertThat(response.national()).isFalse();

        mockServer.verify();
    }


    // =========================================
    // errors 검증
    // =========================================

    @ParameterizedTest
    @ValueSource(strings = {
            """
            ["Request limit reached"]
            """,
            """
            {"requests": "Request limit reached"}
            """
    })
    @DisplayName("외부 API가 오류를 반환하면 ApiFootballResponseException이 발생한다.")
    void callExternalTeamApi_errorResponse(String errors) {
        // given
        String responseBody = """
                {
                    "errors": %s,
                    "results": 0,
                    "response": []
                }
                """.formatted(errors);

        mockTeamResponse(responseBody);

        // when && then
        assertThatThrownBy(() ->
                apiFootballHttpClient.callExternalTeamApi(TEAM_API_ID))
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
    @DisplayName("errors 필드의 구조가 올바르지 않으면 예외가 발생한다.")
    void callExternalTeamApi_invalidErrors(String errors) {
        // given
        String responseBody = """
                {
                    "errors": %s,
                    "results": 1,
                    "response": [
                        {
                            "team": {
                                "id": 123,
                                "name": "testTeam"
                            }
                        }
                    ]
                }
                """.formatted(errors);

        mockTeamResponse(responseBody);

        // when && then
        assertInvalidResponse();
    }


    @Test
    @DisplayName("errors 필드가 누락되면 예외가 발생한다.")
    void callExternalTeamApi_missingErrors() {
        // given
        String responseBody = """
                {
                    "results": 1,
                    "response": [
                        {
                            "team": {
                                "id": 123,
                                "name": "testTeam"
                            }
                        }
                    ]
                }
                """;

        mockTeamResponse(responseBody);

        // when && then
        assertInvalidResponse();
    }


    // =========================================
    // 응답 Body 검증
    // =========================================

    @Test
    @DisplayName("외부 API의 응답 Body가 없으면 예외가 발생한다.")
    void callExternalTeamApi_emptyBody() {
        // given
        mockServer.expect(requestTo(REQUEST_URL))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess());

        // when && then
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
                    "team": {
                        "id": 123,
                        "name": "team1"
                    }
                },
                {
                    "team": {
                        "id": 456,
                        "name": "team2"
                    }
                }
            ]
            """
    })
    @DisplayName("단일 팀 조회의 response 배열이 유효하지 않으면 예외가 발생한다.")
    void callExternalTeamApi_invalidResponse(String response) {
        // given
        String responseBody = """
                {
                    "errors": [],
                    "response": %s
                }
                """.formatted(response);

        mockTeamResponse(responseBody);

        // when && then
        assertInvalidResponse();
    }


    @Test
    @DisplayName("response 필드가 누락되면 예외가 발생한다.")
    void callExternalTeamApi_missingResponse() {
        // given
        String responseBody = """
                {
                    "errors": [],
                    "results": 1
                }
                """;

        mockTeamResponse(responseBody);

        // when && then
        assertInvalidResponse();
    }


    // =========================================
    // team 객체 검증
    // =========================================

    @ParameterizedTest
    @ValueSource(strings = {
            "[null]",
            "[{}]",
            """
            [
                {
                    "team": null
                }
            ]
            """
    })
    @DisplayName("response 내부의 팀 객체가 유효하지 않으면 예외가 발생한다.")
    void callExternalTeamApi_invalidTeam(String response) {
        // given
        String responseBody = """
                {
                    "errors": [],
                    "results": 1,
                    "response": %s
                }
                """.formatted(response);

        mockTeamResponse(responseBody);

        // when && then
        assertInvalidResponse();
    }


    // =========================================
    // team.id 검증
    // =========================================

    @ParameterizedTest
    @ValueSource(strings = {
            "null",
            "0",
            "-1"
    })
    @DisplayName("응답의 팀 ID가 null이거나 0 이하이면 예외가 발생한다.")
    void callExternalTeamApi_invalidTeamId(String teamId) {
        // given
        String responseBody = """
                {
                    "errors": [],
                    "results": 1,
                    "response": [
                        {
                            "team": {
                                "id": %s,
                                "name": "testTeam"
                            }
                        }
                    ]
                }
                """.formatted(teamId);

        mockTeamResponse(responseBody);

        // when && then
        assertInvalidResponse();
    }


    @Test
    @DisplayName("응답의 팀 ID가 누락되면 예외가 발생한다.")
    void callExternalTeamApi_missingTeamId() {
        // given
        String responseBody = """
                {
                    "errors": [],
                    "results": 1,
                    "response": [
                        {
                            "team": {
                                "name": "testTeam"
                            }
                        }
                    ]
                }
                """;

        mockTeamResponse(responseBody);

        // when && then
        assertInvalidResponse();
    }


    // =========================================
    // team.name 검증
    // =========================================

    @ParameterizedTest
    @ValueSource(strings = {
            "null",
            "\"\"",
            "\"   \""
    })
    @DisplayName("응답의 팀 이름이 null이거나 비어 있으면 예외가 발생한다.")
    void callExternalTeamApi_invalidTeamName(String teamName) {
        // given
        String responseBody = """
                {
                    "errors": [],
                    "results": 1,
                    "response": [
                        {
                            "team": {
                                "id": 123,
                                "name": %s
                            }
                        }
                    ]
                }
                """.formatted(teamName);

        mockTeamResponse(responseBody);

        // when && then
        assertInvalidResponse();
    }


    @Test
    @DisplayName("응답의 팀 이름이 누락되면 예외가 발생한다.")
    void callExternalTeamApi_missingTeamName() {
        // given
        String responseBody = """
                {
                    "errors": [],
                    "results": 1,
                    "response": [
                        {
                            "team": {
                                "id": 123
                            }
                        }
                    ]
                }
                """;

        mockTeamResponse(responseBody);

        // when && then
        assertInvalidResponse();
    }


    // =========================================
    // 테스트 공통 메서드
    // =========================================

    private void mockTeamResponse(String responseBody) {
        mockServer.expect(requestTo(REQUEST_URL))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess(
                        responseBody,
                        MediaType.APPLICATION_JSON
                ));
    }


    private void assertInvalidResponse() {
        assertThatThrownBy(() ->
                apiFootballHttpClient.callExternalTeamApi(TEAM_API_ID))
                .isInstanceOf(InvalidApiFootballResponseException.class);

        mockServer.verify();
    }

    // 리그 팀 동기화
    private static final LeagueCode LEAGUE = LeagueCode.EPL;
    private static final int SEASON = 2026;
    private static final String LEAGUE_URL = "https://football.test/teams?league=39&season=2026";

    @ParameterizedTest
    @ValueSource(strings = {"[]", "{}"})
    @DisplayName("정상적인 리그 응답은 모든 팀을 순서대로 반환한다.")
    void callExternalLeagueTeamsApi_success(String errors) {
        mockLeagueResponse("""
                {"errors": %s, "results": 3, "response": [
                    {"team":{"id":42,"name":"Arsenal","country":"England","national":false}},
                    {"team":{"id":49,"name":"Chelsea","country":"England","national":false}},
                    {"team":{"id":40,"name":"Liverpool","country":"England","national":false}}
                ]}
                """.formatted(errors));

        assertThat(apiFootballHttpClient.callExternalLeagueTeamsApi(LEAGUE, SEASON))
                .containsExactly(
                        new ApiFootballTeamResponse.TeamData(42L, "Arsenal", "England", false),
                        new ApiFootballTeamResponse.TeamData(49L, "Chelsea", "England", false),
                        new ApiFootballTeamResponse.TeamData(40L, "Liverpool", "England", false));
        mockServer.verify();
    }

    @Test
    @DisplayName("리그 응답에 팀이 한 개만 있어도 반환한다.")
    void callExternalLeagueTeamsApi_singleTeam() {
        mockLeagueResponse("""
                {"errors": [], "results": 1, "response": [
                    {"team":{"id":42,"name":"Arsenal","country":"England","national":false}}
                ]}
                """);
        assertThat(apiFootballHttpClient.callExternalLeagueTeamsApi(LEAGUE, SEASON))
                .containsExactly(new ApiFootballTeamResponse.TeamData(42L, "Arsenal", "England", false));
        mockServer.verify();
    }

    @ParameterizedTest
    @ValueSource(strings = {"[\"API error\"]", "{\"requests\":\"Request limit reached\"}"})
    @DisplayName("정상 팀 데이터가 있어도 errors에 오류가 있으면 실패한다.")
    void callExternalLeagueTeamsApi_apiError(String errors) {
        mockLeagueResponse(leagueBody(errors, "[{\"team\":{\"id\":42,\"name\":\"Arsenal\"}}]"));
        assertThatThrownBy(() -> apiFootballHttpClient.callExternalLeagueTeamsApi(LEAGUE, SEASON))
                .isInstanceOf(ApiFootballResponseException.class);
        mockServer.verify();
    }

    @ParameterizedTest
    @ValueSource(strings = {"null", "123", "true", "\"invalid\""})
    @DisplayName("errors 형식이 잘못되면 실패한다.")
    void callExternalLeagueTeamsApi_invalidErrors(String errors) {
        assertInvalidLeagueResponse(leagueBody(errors, "[{\"team\":{\"id\":42,\"name\":\"Arsenal\"}}]"));
    }

    @Test
    @DisplayName("errors 필드가 누락되면 실패한다.")
    void callExternalLeagueTeamsApi_missingErrors() {
        assertInvalidLeagueResponse("""
                {"response":[{"team":{"id":42,"name":"Arsenal"}}]}
                """);
    }

    @Test
    @DisplayName("응답 Body가 없으면 실패한다.")
    void callExternalLeagueTeamsApi_emptyBody() {
        mockServer.expect(requestTo(LEAGUE_URL))
                .andExpect(method(HttpMethod.GET)).andRespond(withSuccess());
        assertLeagueInvalid();
    }

    @ParameterizedTest
    @ValueSource(strings = {"null", "[]"})
    @DisplayName("response 배열이 null이거나 비어 있으면 실패한다.")
    void callExternalLeagueTeamsApi_invalidResponse(String response) {
        assertInvalidLeagueResponse(leagueBody("[]", response));
    }

    @Test
    @DisplayName("response 필드가 누락되면 실패한다.")
    void callExternalLeagueTeamsApi_missingResponse() {
        assertInvalidLeagueResponse("{\"errors\":[],\"results\":0}");
    }

    @ParameterizedTest
    @ValueSource(strings = {"null", "{}", "{\"team\":null}"})
    @DisplayName("여러 팀 중 잘못된 team 객체가 있으면 전체 응답을 거부한다.")
    void callExternalLeagueTeamsApi_invalidTeamObject(String item) {
        assertInvalidLeagueResponse(leagueBodyWithInvalidItem(item));
    }

    @ParameterizedTest
    @ValueSource(strings = {"null", "0", "-1"})
    @DisplayName("여러 팀 중 잘못된 팀 ID가 있으면 전체 응답을 거부한다.")
    void callExternalLeagueTeamsApi_invalidTeamId(String id) {
        assertInvalidLeagueResponse(leagueBodyWithInvalidItem(
                "{\"team\":{\"id\":%s,\"name\":\"Chelsea\"}}".formatted(id)));
    }

    @ParameterizedTest
    @ValueSource(strings = {"null", "\"\"", "\"   \""})
    @DisplayName("여러 팀 중 잘못된 팀 이름이 있으면 전체 응답을 거부한다.")
    void callExternalLeagueTeamsApi_invalidTeamName(String name) {
        assertInvalidLeagueResponse(leagueBodyWithInvalidItem(
                "{\"team\":{\"id\":49,\"name\":%s}}".formatted(name)));
    }

    @ParameterizedTest
    @ValueSource(strings = {"{\"team\":{\"name\":\"Chelsea\"}}", "{\"team\":{\"id\":49}}"})
    @DisplayName("필수 팀 필드가 누락되면 전체 응답을 거부한다.")
    void callExternalLeagueTeamsApi_missingTeamField(String item) {
        assertInvalidLeagueResponse(leagueBodyWithInvalidItem(item));
    }

    @ParameterizedTest
    @ValueSource(strings = {"Arsenal", "differentTeamName"})
    @DisplayName("팀 이름과 관계없이 외부 팀 ID가 중복되면 실패한다.")
    void callExternalLeagueTeamsApi_duplicateTeamId(String name) {
        assertInvalidLeagueResponse(leagueBodyWithInvalidItem(
                "{\"team\":{\"id\":42,\"name\":\"%s\"}}".formatted(name)));
    }

    @Test
    @DisplayName("외부 API HTTP 500 오류를 전파한다.")
    void callExternalLeagueTeamsApi_httpFailure() {
        mockServer.expect(requestTo(LEAGUE_URL))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withStatus(HttpStatus.INTERNAL_SERVER_ERROR));
        assertThatThrownBy(() -> apiFootballHttpClient.callExternalLeagueTeamsApi(LEAGUE, SEASON))
                .isInstanceOf(HttpServerErrorException.class);
        mockServer.verify();
    }

    private void mockLeagueResponse(String body) {
        mockServer.expect(requestTo(LEAGUE_URL))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess(body, MediaType.APPLICATION_JSON));
    }

    private void assertInvalidLeagueResponse(String body) {
        mockLeagueResponse(body);
        assertLeagueInvalid();
    }

    private void assertLeagueInvalid() {
        assertThatThrownBy(() -> apiFootballHttpClient.callExternalLeagueTeamsApi(LEAGUE, SEASON))
                .isInstanceOf(InvalidApiFootballResponseException.class);
        mockServer.verify();
    }

    private String leagueBody(String errors, String response) {
        return "{\"errors\":%s,\"response\":%s}".formatted(errors, response);
    }

    private String leagueBodyWithInvalidItem(String item) {
        return """
                {"errors": [], "results": 3, "response": [
                    {"team":{"id":42,"name":"Arsenal"}},
                    %s,
                    {"team":{"id":40,"name":"Liverpool"}}
                ]}
                """.formatted(item);
    }
}
