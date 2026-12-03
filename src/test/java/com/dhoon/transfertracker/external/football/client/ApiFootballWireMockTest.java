package com.dhoon.transfertracker.external.football.client;

import com.dhoon.transfertracker.external.football.config.ApiFootballConfig;
import com.dhoon.transfertracker.external.football.dto.response.ApiFootballPlayerTransfersResponse;
import com.github.tomakehurst.wiremock.WireMockServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;
import org.springframework.web.client.RestClient;

import static com.github.tomakehurst.wiremock.client.WireMock.*;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.options;
import static org.assertj.core.api.Assertions.assertThat;

@SpringJUnitConfig(classes = {
        ApiFootballConfig.class,
        ApiFootballHttpClient.class,
        ApiFootballWireMockTest.TestConfig.class
})
@TestPropertySource(
        locations = "classpath:application-sync-benchmark.properties"
)
class ApiFootballWireMockTest {

    private static WireMockServer wireMockServer;

    @Autowired
    private ApiFootballHttpClient apiFootballHttpClient;

    @BeforeAll
    static void startServer() {
        wireMockServer = new WireMockServer(
                options().port(18089).bindAddress("127.0.0.1")
        );

        wireMockServer.start();
    }

    @BeforeEach
    void resetServer() {
        wireMockServer.resetAll();
    }

    @AfterAll
    static void stopServer() {
        if (wireMockServer != null) {
            wireMockServer.stop();
        }
    }

    @Test
    @DisplayName("WireMock 서버에서 선수의 이적 정보를 정상적으로 조회한다")
    void callExternalPlayerTransferApi() {
        // given
        Long playerApiId = 100L;

        wireMockServer.stubFor(
                get(urlPathEqualTo("/transfers"))
                        .withQueryParam("player", equalTo("100"))
                        .withHeader(
                                "x-apisports-key",
                                equalTo("test-api-key")
                        )
                        .willReturn(
                                aResponse()
                                        .withStatus(200)
                                        .withHeader(
                                                "Content-Type",
                                                "application/json"
                                        )
                                        .withFixedDelay(300)
                                        .withBody(createResponse(playerApiId))
                        )
        );

        // when
        ApiFootballPlayerTransfersResponse.ResponseItem result =
                apiFootballHttpClient.callExternalPlayerTransferApi(
                        playerApiId
                );

        // then
        assertThat(result).isNotNull();

        assertThat(result.player().id())
                .isEqualTo(playerApiId);

        assertThat(result.player().name())
                .isEqualTo("Benchmark Player 100");

        assertThat(result.transfers())
                .hasSize(1);

        ApiFootballPlayerTransfersResponse.TransferData transfer =
                result.transfers().getFirst();

        assertThat(transfer.date())
                .isEqualTo("2026-07-01");

        assertThat(transfer.type())
                .isEqualTo("Free");

        assertThat(transfer.teams().in().id())
                .isEqualTo(900001L);

        assertThat(transfer.teams().out().id())
                .isEqualTo(900002L);

        wireMockServer.verify(
                1,
                getRequestedFor(urlPathEqualTo("/transfers"))
                        .withQueryParam("player", equalTo("100"))
                        .withHeader(
                                "x-apisports-key",
                                equalTo("test-api-key")
                        )
        );
    }

    private String createResponse(Long playerApiId) {
        return """
                {
                    "errors": [],
                    "results": 1,
                    "response": [
                        {
                            "player": {
                                "id": %d,
                                "name": "Benchmark Player %d"
                            },
                            "transfers": [
                                {
                                    "date": "2026-07-01",
                                    "type": "Free",
                                    "teams": {
                                        "in": {
                                            "id": 900001,
                                            "name": "Benchmark Team A",
                                            "logo": "https://example.com/team-a.png"
                                        },
                                        "out": {
                                            "id": 900002,
                                            "name": "Benchmark Team B",
                                            "logo": "https://example.com/team-b.png"
                                        }
                                    }
                                }
                            ]
                        }
                    ]
                }
                """.formatted(playerApiId, playerApiId);
    }

    @Configuration(proxyBeanMethods = false)
    static class TestConfig {

        @Bean
        RestClient.Builder restClientBuilder() {
            return RestClient.builder();
        }
    }
}