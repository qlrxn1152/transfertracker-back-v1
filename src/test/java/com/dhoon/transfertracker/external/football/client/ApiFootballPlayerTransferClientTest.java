package com.dhoon.transfertracker.external.football.client;

import com.dhoon.transfertracker.external.football.dto.response.ApiFootballPlayerTransfersResponse;
import com.dhoon.transfertracker.external.football.exception.ApiFootballResponseException;
import com.dhoon.transfertracker.external.football.exception.InvalidApiFootballResponseException;
import com.dhoon.transfertracker.monitoring.ExternalApiMetrics;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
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
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.RestClient;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.BDDMockito.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;

@ExtendWith(MockitoExtension.class)
class ApiFootballPlayerTransferClientTest {

    private static final Long PLAYER_API_ID = 100L;

    private static final String REQUEST_URL =
            "https://football.test/transfers?player=100";

    private static final String VALID_PLAYER = """
            {
                "id": 100,
                "name": "Saka"
            }
            """;

    private static final String VALID_IN_TEAM = """
            {
                "id": 49,
                "name": "Chelsea",
                "logo": "chelsea-logo"
            }
            """;

    private static final String VALID_OUT_TEAM = """
            {
                "id": 42,
                "name": "Arsenal",
                "logo": "arsenal-logo"
            }
            """;

    private static final String VALID_TEAMS = """
            {
                "in": %s,
                "out": %s
            }
            """.formatted(VALID_IN_TEAM, VALID_OUT_TEAM);

    private static final String VALID_TRANSFER = """
            {
                "date": "2026-07-01",
                "type": "Loan",
                "teams": %s
            }
            """.formatted(VALID_TEAMS);

    private static final String VALID_TRANSFERS =
            "[" + VALID_TRANSFER + "]";

    private static final String METER_NAME =
            "veyro.external.api.duration";

    private MockRestServiceServer mockServer;

    private ApiFootballHttpClient apiFootballHttpClient;

    @Mock
    private ObjectProvider<ExternalApiMetrics>
            externalApiMetricsProvider;


    @BeforeEach
    void setUp() {

        RestClient.Builder builder = RestClient.builder()
                .baseUrl("https://football.test");

        mockServer = MockRestServiceServer
                .bindTo(builder)
                .build();

        apiFootballHttpClient = new ApiFootballHttpClient(
                builder.build(),
                externalApiMetricsProvider
        );
    }


    @AfterEach
    void verifyMockServer() {
        mockServer.verify();
    }


    // ================================================
    // 정상 응답
    // ================================================

    @ParameterizedTest
    @ValueSource(strings = {"[]", "{}"})
    @DisplayName("정상적인 선수 이적 응답을 ResponseItem으로 반환한다")
    void callExternalPlayerTransferApi_success(String errors) {

        // given
        mockResponse(createResponse(
                errors,
                VALID_PLAYER,
                VALID_TRANSFERS
        ));

        // when
        ApiFootballPlayerTransfersResponse.ResponseItem response =
                apiFootballHttpClient.callExternalPlayerTransferApi(
                        PLAYER_API_ID
                );

        // then
        assertThat(response).isNotNull();

        assertThat(response.player().id()).isEqualTo(100L);
        assertThat(response.player().name()).isEqualTo("Saka");

        assertThat(response.transfers()).hasSize(1);

        var transfer = response.transfers().getFirst();

        assertThat(transfer.date()).isEqualTo("2026-07-01");
        assertThat(transfer.type()).isEqualTo("Loan");

        assertThat(transfer.teams().in().id()).isEqualTo(49L);
        assertThat(transfer.teams().in().name()).isEqualTo("Chelsea");

        assertThat(transfer.teams().out().id()).isEqualTo(42L);
        assertThat(transfer.teams().out().name()).isEqualTo("Arsenal");
    }


    @Test
    @DisplayName("여러 이적 기록을 기존 응답 순서대로 반환한다")
    void callExternalPlayerTransferApi_multipleTransfers() {

        // given
        String transfers = """
                [
                    %s,
                    {
                        "date": "2024-07-01",
                        "type": "Free",
                        "teams": {
                            "in": {
                                "id": 42,
                                "name": "Arsenal"
                            },
                            "out": {
                                "id": 40,
                                "name": "Liverpool"
                            }
                        }
                    }
                ]
                """.formatted(VALID_TRANSFER);

        mockResponse(createResponse(
                "[]",
                VALID_PLAYER,
                transfers
        ));

        // when
        var response =
                apiFootballHttpClient.callExternalPlayerTransferApi(
                        PLAYER_API_ID
                );

        // then
        assertThat(response.transfers()).hasSize(2);

        assertThat(response.transfers())
                .extracting(
                        ApiFootballPlayerTransfersResponse.TransferData::date
                )
                .containsExactly(
                        "2026-07-01",
                        "2024-07-01"
                );

        assertThat(response.transfers())
                .extracting(
                        ApiFootballPlayerTransfersResponse.TransferData::type
                )
                .containsExactly("Loan", "Free");

        assertThat(response.transfers())
                .extracting(t -> t.teams().in().id())
                .containsExactly(49L, 42L);

        assertThat(response.transfers())
                .extracting(t -> t.teams().out().id())
                .containsExactly(42L, 40L);
    }


    @Test
    @DisplayName("이적 기록이 없는 선수도 정상적인 ResponseItem을 반환한다")
    void callExternalPlayerTransferApi_emptyTransfers() {

        // given
        mockResponse(createResponse(
                "[]",
                VALID_PLAYER,
                "[]"
        ));

        // when
        var response =
                apiFootballHttpClient.callExternalPlayerTransferApi(
                        PLAYER_API_ID
                );

        // then
        assertThat(response).isNotNull();
        assertThat(response.player().id()).isEqualTo(100L);
        assertThat(response.player().name()).isEqualTo("Saka");

        assertThat(response.transfers())
                .isNotNull()
                .isEmpty();
    }


    @Test
    @DisplayName("응답 DTO에 선언하지 않은 추가 필드는 무시한다")
    void callExternalPlayerTransferApi_unknownFields() {

        // given
        String responseBody = """
                {
                    "get": "transfers",
                    "parameters": {
                        "player": "100"
                    },
                    "errors": [],
                    "results": 1,
                    "paging": {
                        "current": 1,
                        "total": 1
                    },
                    "response": [
                        {
                            "update": "2026-07-01T00:00:00+00:00",
                            "player": {
                                "id": 100,
                                "name": "Saka",
                                "unknownPlayerField": true
                            },
                            "transfers": [
                                {
                                    "date": "2026-07-01",
                                    "type": "Loan",
                                    "unknownTransferField": "value",
                                    "teams": {
                                        "unknownTeamsField": 123,
                                        "in": {
                                            "id": 49,
                                            "name": "Chelsea",
                                            "unknownTeamField": true
                                        },
                                        "out": {
                                            "id": 42,
                                            "name": "Arsenal"
                                        }
                                    }
                                }
                            ]
                        }
                    ]
                }
                """;

        mockResponse(responseBody);

        // when
        var response =
                apiFootballHttpClient.callExternalPlayerTransferApi(
                        PLAYER_API_ID
                );

        // then
        assertThat(response.player().id()).isEqualTo(100L);
        assertThat(response.transfers()).hasSize(1);

        assertThat(response.transfers().getFirst().teams().in().id())
                .isEqualTo(49L);
    }


    // ================================================
    // 선택적 필드
    // ================================================

    @ParameterizedTest
    @ValueSource(strings = {
            "",
            ", \"logo\": null",
            ", \"logo\": \"\"",
            ", \"logo\": \"   \"",
            ", \"logo\": \"null\""
    })
    @DisplayName("팀 logo가 누락되거나 유효하지 않아도 정상적으로 반환한다")
    void callExternalPlayerTransferApi_optionalLogo(
            String logoField
    ) {

        // given
        String inTeam = """
                {
                    "id": 49,
                    "name": "Chelsea"
                    %s
                }
                """.formatted(logoField);

        String outTeam = """
                {
                    "id": 42,
                    "name": "Arsenal"
                    %s
                }
                """.formatted(logoField);

        String transfer = createTransfer(
                "\"2026-07-01\"",
                "\"Loan\"",
                createTeams(inTeam, outTeam)
        );

        mockResponse(createResponse(
                "[]",
                VALID_PLAYER,
                "[" + transfer + "]"
        ));

        // when
        var response =
                apiFootballHttpClient.callExternalPlayerTransferApi(
                        PLAYER_API_ID
                );

        // then
        assertThat(response.transfers()).hasSize(1);

        assertThat(response.transfers().getFirst().teams().in().id())
                .isEqualTo(49L);

        assertThat(response.transfers().getFirst().teams().out().id())
                .isEqualTo(42L);
    }


    // ================================================
    // API errors 검증
    // ================================================

    @ParameterizedTest
    @ValueSource(strings = {
            "[\"Request limit reached\"]",
            "{\"requests\":\"Request limit reached\"}"
    })
    @DisplayName("API 오류가 존재하면 ApiFootballResponseException이 발생한다")
    void callExternalPlayerTransferApi_apiErrors(String errors) {

        // given
        mockResponse(createResponse(
                errors,
                VALID_PLAYER,
                VALID_TRANSFERS
        ));

        // when & then
        assertThatThrownBy(() ->
                apiFootballHttpClient.callExternalPlayerTransferApi(
                        PLAYER_API_ID
                )
        ).isInstanceOf(ApiFootballResponseException.class);
    }


    @ParameterizedTest
    @ValueSource(strings = {
            "null",
            "\"error\"",
            "123",
            "true"
    })
    @DisplayName("errors 필드의 구조가 잘못되면 예외가 발생한다")
    void callExternalPlayerTransferApi_invalidErrors(
            String errors
    ) {

        // given
        mockResponse(createResponse(
                errors,
                VALID_PLAYER,
                VALID_TRANSFERS
        ));

        // when & then
        assertInvalidResponse();
    }


    @Test
    @DisplayName("errors 필드가 누락되면 예외가 발생한다")
    void callExternalPlayerTransferApi_missingErrors() {

        // given
        mockResponse("""
                {
                    "results": 1,
                    "response": [
                        {
                            "player": %s,
                            "transfers": %s
                        }
                    ]
                }
                """.formatted(
                VALID_PLAYER,
                VALID_TRANSFERS
        ));

        // when & then
        assertInvalidResponse();
    }


    @Test
    @DisplayName("API errors를 response 구조보다 먼저 검증한다")
    void callExternalPlayerTransferApi_validateErrorsFirst() {

        // given
        mockResponse("""
                {
                    "errors": {
                        "requests": "Request limit reached"
                    },
                    "results": 0,
                    "response": null
                }
                """);

        // when & then
        assertThatThrownBy(() ->
                apiFootballHttpClient.callExternalPlayerTransferApi(
                        PLAYER_API_ID
                )
        ).isInstanceOf(ApiFootballResponseException.class);
    }


    // ================================================
    // 전체 응답 구조 검증
    // ================================================

    @Test
    @DisplayName("HTTP 응답 Body가 없으면 예외가 발생한다")
    void callExternalPlayerTransferApi_emptyBody() {

        // given
        mockResponse("");

        // when & then
        assertInvalidResponse();
    }


    @Test
    @DisplayName("HTTP 204 응답은 유효하지 않은 응답으로 처리한다")
    void callExternalPlayerTransferApi_noContent() {

        // given
        mockServer.expect(requestTo(REQUEST_URL))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withStatus(HttpStatus.NO_CONTENT));

        // when & then
        assertInvalidResponse();
    }


    @ParameterizedTest
    @ValueSource(strings = {
            "null",
            "[]",
            "[null]",
            "[{}, {}]"
    })
    @DisplayName("response 리스트가 유효하지 않으면 예외가 발생한다")
    void callExternalPlayerTransferApi_invalidResponseItems(
            String responseItems
    ) {

        // given
        mockResponse(createEnvelope(
                "[]",
                responseItems
        ));

        // when & then
        assertInvalidResponse();
    }


    @Test
    @DisplayName("response 필드가 누락되면 예외가 발생한다")
    void callExternalPlayerTransferApi_missingResponse() {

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
    @DisplayName("정상적인 선수 정보가 두 개 반환되어도 예외가 발생한다")
    void callExternalPlayerTransferApi_multipleResponseItems() {

        // given
        String item = createResponseItem(
                VALID_PLAYER,
                VALID_TRANSFERS
        );

        String items = "[" + item + "," + item + "]";

        mockResponse(createEnvelope(
                "[]",
                items
        ));

        // when & then
        assertInvalidResponse();
    }


    // ================================================
    // PlayerData 검증
    // ================================================

    @Test
    @DisplayName("player 정보가 null이면 예외가 발생한다")
    void callExternalPlayerTransferApi_nullPlayer() {

        // given
        mockResponse(createResponse(
                "[]",
                "null",
                VALID_TRANSFERS
        ));

        // when & then
        assertInvalidResponse();
    }


    @Test
    @DisplayName("player 필드가 누락되면 예외가 발생한다")
    void callExternalPlayerTransferApi_missingPlayer() {

        // given
        mockResponse(createEnvelope(
                "[]",
                """
                [
                    {
                        "transfers": %s
                    }
                ]
                """.formatted(VALID_TRANSFERS)
        ));

        // when & then
        assertInvalidResponse();
    }


    @ParameterizedTest
    @ValueSource(strings = {
            "null",
            "0",
            "-1",
            "-100"
    })
    @DisplayName("선수 ID가 null 또는 0 이하이면 예외가 발생한다")
    void callExternalPlayerTransferApi_invalidPlayerId(
            String playerId
    ) {

        // given
        String player = """
                {
                    "id": %s,
                    "name": "Saka"
                }
                """.formatted(playerId);

        mockResponse(createResponse(
                "[]",
                player,
                VALID_TRANSFERS
        ));

        // when & then
        assertInvalidResponse();
    }


    @Test
    @DisplayName("요청한 선수 ID와 응답 선수 ID가 다르면 예외가 발생한다")
    void callExternalPlayerTransferApi_playerIdMismatch() {

        // given
        String player = """
                {
                    "id": 200,
                    "name": "Rice"
                }
                """;

        mockResponse(createResponse(
                "[]",
                player,
                VALID_TRANSFERS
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
            "\" NULL \"",
            "\"\\t\""
    })
    @DisplayName("선수 이름이 유효하지 않으면 예외가 발생한다")
    void callExternalPlayerTransferApi_invalidPlayerName(
            String playerName
    ) {

        // given
        String player = """
                {
                    "id": 100,
                    "name": %s
                }
                """.formatted(playerName);

        mockResponse(createResponse(
                "[]",
                player,
                VALID_TRANSFERS
        ));

        // when & then
        assertInvalidResponse();
    }


    // ================================================
    // transfers 리스트 검증
    // ================================================

    @Test
    @DisplayName("transfers 리스트가 null이면 예외가 발생한다")
    void callExternalPlayerTransferApi_nullTransfers() {

        // given
        mockResponse(createResponse(
                "[]",
                VALID_PLAYER,
                "null"
        ));

        // when & then
        assertInvalidResponse();
    }


    @Test
    @DisplayName("transfers 필드가 누락되면 예외가 발생한다")
    void callExternalPlayerTransferApi_missingTransfers() {

        // given
        mockResponse(createEnvelope(
                "[]",
                """
                [
                    {
                        "player": %s
                    }
                ]
                """.formatted(VALID_PLAYER)
        ));

        // when & then
        assertInvalidResponse();
    }


    @Test
    @DisplayName("이적 리스트 내부에 null이 존재하면 예외가 발생한다")
    void callExternalPlayerTransferApi_nullTransferItem() {

        // given
        mockResponse(createResponse(
                "[]",
                VALID_PLAYER,
                "[null]"
        ));

        // when & then
        assertInvalidResponse();
    }


    // ================================================
    // 이적 날짜 검증
    // ================================================

    @ParameterizedTest
    @ValueSource(strings = {
            "null",
            "\"\"",
            "\"   \"",
            "\"null\"",
            "\"NULL\"",
            "\"invalid-date\"",
            "\"2026-02-30\"",
            "\"2026-02-29\"",
            "\"2026-13-01\"",
            "\"2026-00-01\"",
            "\"2026-07-32\"",
            "\"2026/07/01\"",
            "\"2026-7-1\"",
            "\"2026-07-01T00:00:00\""
    })
    @DisplayName("이적 날짜가 null이거나 잘못된 형식이면 예외가 발생한다")
    void callExternalPlayerTransferApi_invalidTransferDate(
            String date
    ) {

        // given
        String transfer = createTransfer(
                date,
                "\"Loan\"",
                VALID_TEAMS
        );

        mockResponse(createResponse(
                "[]",
                VALID_PLAYER,
                "[" + transfer + "]"
        ));

        // when & then
        assertInvalidResponse();
    }


    @Test
    @DisplayName("윤년의 유효한 날짜는 정상적으로 반환한다")
    void callExternalPlayerTransferApi_validLeapDate() {

        // given
        String transfer = createTransfer(
                "\"2024-02-29\"",
                "\"Loan\"",
                VALID_TEAMS
        );

        mockResponse(createResponse(
                "[]",
                VALID_PLAYER,
                "[" + transfer + "]"
        ));

        // when
        var response =
                apiFootballHttpClient.callExternalPlayerTransferApi(
                        PLAYER_API_ID
                );

        // then
        assertThat(response.transfers().getFirst().date())
                .isEqualTo("2024-02-29");
    }


    // ================================================
    // 이적 유형 검증
    // ================================================

    @ParameterizedTest
    @ValueSource(strings = {
            "null",
            "\"\"",
            "\"   \"",
            "\"null\"",
            "\" NULL \"",
            "\"\\t\""
    })
    @DisplayName("이적 유형이 유효하지 않으면 예외가 발생한다")
    void callExternalPlayerTransferApi_invalidTransferType(
            String type
    ) {

        // given
        String transfer = createTransfer(
                "\"2026-07-01\"",
                type,
                VALID_TEAMS
        );

        mockResponse(createResponse(
                "[]",
                VALID_PLAYER,
                "[" + transfer + "]"
        ));

        // when & then
        assertInvalidResponse();
    }


    @ParameterizedTest
    @ValueSource(strings = {
            "Free",
            "Loan",
            "Permanent",
            "N/A",
            "€ 50M"
    })
    @DisplayName("유효한 이적 유형과 이적료 문자열을 허용한다")
    void callExternalPlayerTransferApi_validTransferType(
            String type
    ) {

        // given
        String transfer = createTransfer(
                "\"2026-07-01\"",
                "\"" + type + "\"",
                VALID_TEAMS
        );

        mockResponse(createResponse(
                "[]",
                VALID_PLAYER,
                "[" + transfer + "]"
        ));

        // when
        var response =
                apiFootballHttpClient.callExternalPlayerTransferApi(
                        PLAYER_API_ID
                );

        // then
        assertThat(response.transfers().getFirst().type())
                .isEqualTo(type);
    }


    // ================================================
    // TransferTeams 검증
    // ================================================

    @ParameterizedTest
    @ValueSource(strings = {
            "null",
            "{}",
            "{\"in\": null, \"out\": null}",
            "{\"in\": {\"id\":49,\"name\":\"Chelsea\"}}",
            "{\"out\": {\"id\":42,\"name\":\"Arsenal\"}}"
    })
    @DisplayName("영입 팀 또는 방출 팀 정보가 누락되면 예외가 발생한다")
    void callExternalPlayerTransferApi_invalidTransferTeams(
            String teams
    ) {

        // given
        String transfer = createTransfer(
                "\"2026-07-01\"",
                "\"Loan\"",
                teams
        );

        mockResponse(createResponse(
                "[]",
                VALID_PLAYER,
                "[" + transfer + "]"
        ));

        // when & then
        assertInvalidResponse();
    }


    // ================================================
    // 영입 팀 ID 검증
    // ================================================

    @ParameterizedTest
    @ValueSource(strings = {
            "null",
            "0",
            "-1",
            "-100"
    })
    @DisplayName("영입 팀 ID가 유효하지 않으면 예외가 발생한다")
    void callExternalPlayerTransferApi_invalidInTeamId(
            String teamId
    ) {

        // given
        String inTeam = """
                {
                    "id": %s,
                    "name": "Chelsea"
                }
                """.formatted(teamId);

        String teams = createTeams(
                inTeam,
                VALID_OUT_TEAM
        );

        mockTransferResponse(teams);

        // when & then
        assertInvalidResponse();
    }


    // ================================================
    // 방출 팀 ID 검증
    // ================================================

    @ParameterizedTest
    @ValueSource(strings = {
            "null",
            "0",
            "-1",
            "-100"
    })
    @DisplayName("방출 팀 ID가 유효하지 않으면 예외가 발생한다")
    void callExternalPlayerTransferApi_invalidOutTeamId(
            String teamId
    ) {

        // given
        String outTeam = """
                {
                    "id": %s,
                    "name": "Arsenal"
                }
                """.formatted(teamId);

        String teams = createTeams(
                VALID_IN_TEAM,
                outTeam
        );

        mockTransferResponse(teams);

        // when & then
        assertInvalidResponse();
    }


    // ================================================
    // 영입 팀 이름 검증
    // ================================================

    @ParameterizedTest
    @ValueSource(strings = {
            "null",
            "\"\"",
            "\"   \"",
            "\"null\"",
            "\" NULL \""
    })
    @DisplayName("영입 팀 이름이 유효하지 않으면 예외가 발생한다")
    void callExternalPlayerTransferApi_invalidInTeamName(
            String teamName
    ) {

        // given
        String inTeam = """
                {
                    "id": 49,
                    "name": %s
                }
                """.formatted(teamName);

        mockTransferResponse(createTeams(
                inTeam,
                VALID_OUT_TEAM
        ));

        // when & then
        assertInvalidResponse();
    }


    // ================================================
    // 방출 팀 이름 검증
    // ================================================

    @ParameterizedTest
    @ValueSource(strings = {
            "null",
            "\"\"",
            "\"   \"",
            "\"null\"",
            "\" NULL \""
    })
    @DisplayName("방출 팀 이름이 유효하지 않으면 예외가 발생한다")
    void callExternalPlayerTransferApi_invalidOutTeamName(
            String teamName
    ) {

        // given
        String outTeam = """
                {
                    "id": 42,
                    "name": %s
                }
                """.formatted(teamName);

        mockTransferResponse(createTeams(
                VALID_IN_TEAM,
                outTeam
        ));

        // when & then
        assertInvalidResponse();
    }


    // ================================================
    // 선수 단위 전체 검증
    // ================================================

    @Test
    @DisplayName("첫 번째 이적 기록이 정상이어도 두 번째 기록이 잘못되면 예외가 발생한다")
    void callExternalPlayerTransferApi_invalidSecondTransfer() {

        // given
        String invalidTransfer = createTransfer(
                "\"2026-02-30\"",
                "\"Loan\"",
                VALID_TEAMS
        );

        String transfers = """
                [
                    %s,
                    %s
                ]
                """.formatted(
                VALID_TRANSFER,
                invalidTransfer
        );

        mockResponse(createResponse(
                "[]",
                VALID_PLAYER,
                transfers
        ));

        // when & then
        assertInvalidResponse();
    }


    @Test
    @DisplayName("이적 목록의 마지막 요소까지 검증한다")
    void callExternalPlayerTransferApi_invalidLastTransfer() {

        // given
        String transfers = """
                [
                    %s,
                    %s,
                    null
                ]
                """.formatted(
                VALID_TRANSFER,
                VALID_TRANSFER
        );

        mockResponse(createResponse(
                "[]",
                VALID_PLAYER,
                transfers
        ));

        // when & then
        assertInvalidResponse();
    }


    // ================================================
    // HTTP 오류
    // ================================================

    @Test
    @DisplayName("외부 API가 HTTP 429를 반환하면 예외를 전달한다")
    void callExternalPlayerTransferApi_rateLimit() {

        // given
        mockServer.expect(requestTo(REQUEST_URL))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withStatus(
                        HttpStatus.TOO_MANY_REQUESTS
                ));

        // when & then
        assertThatThrownBy(() ->
                apiFootballHttpClient.callExternalPlayerTransferApi(
                        PLAYER_API_ID
                )
        ).isInstanceOf(
                HttpClientErrorException.TooManyRequests.class
        );
    }


    @Test
    @DisplayName("외부 API 서버 오류가 발생하면 예외를 전달한다")
    void callExternalPlayerTransferApi_serverError() {

        // given
        mockServer.expect(requestTo(REQUEST_URL))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withStatus(
                        HttpStatus.INTERNAL_SERVER_ERROR
                ));

        // when & then
        assertThatThrownBy(() ->
                apiFootballHttpClient.callExternalPlayerTransferApi(
                        PLAYER_API_ID
                )
        ).isInstanceOf(HttpServerErrorException.class);
    }




    // ================================================
    // Test Fixture
    // ================================================

    private void mockResponse(String responseBody) {

        mockServer.expect(requestTo(REQUEST_URL))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess(
                        responseBody,
                        MediaType.APPLICATION_JSON
                ));
    }


    private void mockTransferResponse(String teams) {

        String transfer = createTransfer(
                "\"2026-07-01\"",
                "\"Loan\"",
                teams
        );

        mockResponse(createResponse(
                "[]",
                VALID_PLAYER,
                "[" + transfer + "]"
        ));
    }


    private void assertInvalidResponse() {

        assertThatThrownBy(() ->
                apiFootballHttpClient.callExternalPlayerTransferApi(
                        PLAYER_API_ID
                )
        ).isInstanceOf(
                InvalidApiFootballResponseException.class
        );
    }


    private String createEnvelope(
            String errors,
            String responseItems
    ) {

        return """
                {
                    "get": "transfers",
                    "parameters": {
                        "player": "100"
                    },
                    "errors": %s,
                    "results": 1,
                    "response": %s
                }
                """.formatted(
                errors,
                responseItems
        );
    }


    private String createResponse(
            String errors,
            String player,
            String transfers
    ) {

        return createEnvelope(
                errors,
                "[" + createResponseItem(
                        player,
                        transfers
                ) + "]"
        );
    }


    private String createResponseItem(
            String player,
            String transfers
    ) {

        return """
                {
                    "player": %s,
                    "transfers": %s
                }
                """.formatted(
                player,
                transfers
        );
    }


    private String createTransfer(
            String date,
            String type,
            String teams
    ) {

        return """
                {
                    "date": %s,
                    "type": %s,
                    "teams": %s
                }
                """.formatted(
                date,
                type,
                teams
        );
    }


    private String createTeams(
            String inTeam,
            String outTeam
    ) {

        return """
                {
                    "in": %s,
                    "out": %s
                }
                """.formatted(
                inTeam,
                outTeam
        );
    }
}