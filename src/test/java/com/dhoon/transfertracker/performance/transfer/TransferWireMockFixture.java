package com.dhoon.transfertracker.performance.transfer;

import com.github.tomakehurst.wiremock.WireMockServer;

import java.util.List;
import java.util.stream.LongStream;

import static com.github.tomakehurst.wiremock.client.WireMock.*;

/**
 * 선수 이적 정보 성능 테스트용 가상 API 응답을 생성한다.
 *
 * 데이터 생성 조건:
 * - 선수당 고유한 팀 4개
 * - 선수당 이적 기록 3개
 * - 서로 다른 선수는 동일한 팀을 공유하지 않는다.
 * - 동일한 입력에 대해 동일한 데이터를 생성한다.
 *
 * Player : Team : Transfer = 1 : 4 : 3
 *
 * 선수 간 동일 Team 생성으로 발생하는 동시성 문제를 제외하고
 * 순차 처리와 병렬 처리의 성능을 비교하기 위한 Fixture이다.
 *
 * 실제 외부 API 호출 및 DB 저장은 수행하지 않는다.
 */
public final class TransferWireMockFixture {

    private static final long PLAYER_API_ID_START = 991000000L;
    private static final long TEAM_API_ID_START = 992000000L;

    public static final int TRANSFERS_PER_PLAYER = 3;
    public static final int TEAMS_PER_PLAYER = 4;

    private TransferWireMockFixture() {
    }

    /**
     * 지정된 선수 수만큼 테스트용 선수 API ID를 생성한다.
     *
     * PLAYER_API_ID_START부터 순차적으로 ID를 할당한다.
     * 동일한 선수 수를 전달하면 항상 동일한 ID 목록을 반환한다.
     * DB 데이터는 변경하지 않는다.
     *
     * @param playerCount 동기화 대상 선수 수
     * @return 테스트용 선수 API ID 목록
     */
    public static List<Long> createPlayerApiIds(int playerCount) {

        if (playerCount <= 0) {
            throw new IllegalArgumentException(
                    "playerCount must be positive."
            );
        }

        return LongStream.range(0, playerCount)
                .map(index -> PLAYER_API_ID_START + index)
                .boxed()
                .toList();
    }

    /**
     * 특정 선수에게 할당할 고유한 팀 API ID 4개를 생성한다.
     *
     * 선수 API ID를 기준으로 팀 ID의 범위를 계산하므로
     * 서로 다른 선수 사이에서 팀 ID가 중복되지 않는다.
     *
     * 선수 간 동일 Team 생성으로 발생하는 Unique Constraint
     * 충돌을 기본 성능 테스트에서 제외하기 위한 목적이다.
     *
     * Fixture 데이터 삭제 시에도 동일한 메서드를 사용한다.
     *
     * @param playerApiId 테스트 대상 선수 API ID
     * @return 해당 선수에게 할당된 팀 API ID 목록
     */
    public static List<Long> createTeamApiIds(Long playerApiId) {

        long index = playerApiId - PLAYER_API_ID_START;

        long firstTeamApiId =
                TEAM_API_ID_START + index * TEAMS_PER_PLAYER;

        return LongStream.range(0, TEAMS_PER_PLAYER)
                .map(offset -> firstTeamApiId + offset)
                .boxed()
                .toList();
    }

    /**
     * WireMock에 선수별 이적 정보 조회 API 응답을 등록한다.
     *
     * 요청 조건:
     * - GET /transfers
     * - Query Parameter: player={playerApiId}
     * - Header: x-apisports-key=test-api-key
     *
     * 응답 조건:
     * - HTTP Status 200
     * - Content-Type: application/json
     * - 지정된 고정 응답 지연 시간
     * - 선수별 이적 기록 3건
     *
     * Stubbing 등록 자체는 성능 측정에 포함하지 않는다.
     * 실제 동기화 과정에서 발생하는 HTTP 요청 및 응답 대기는
     * 성능 측정에 포함한다.
     *
     * @param wireMockServer 응답을 등록할 WireMock 서버
     * @param playerApiIds 대상 선수 API ID 목록
     * @param delayMillis 외부 API 고정 응답 지연 시간(ms)
     */
    public static void stubPlayerTransfers(
            WireMockServer wireMockServer,
            List<Long> playerApiIds,
            int delayMillis
    ) {

        for (Long playerApiId : playerApiIds) {

            wireMockServer.stubFor(
                    get(urlPathEqualTo("/transfers"))
                            .withQueryParam(
                                    "player",
                                    equalTo(playerApiId.toString())
                            )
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
                                            .withFixedDelay(delayMillis)
                                            .withBody(
                                                    createResponse(playerApiId)
                                            )
                            )
            );
        }
    }

    /**
     * 특정 선수의 API-Football 이적 정보 응답 JSON을 생성한다.
     *
     * 생성되는 이적 기록:
     * - 2026-07-01: Team 3 -> Team 4 (Loan)
     * - 2024-07-01: Team 2 -> Team 3 (Free)
     * - 2022-07-01: Team 1 -> Team 2 (Loan)
     *
     * 2026-07-01의 최신 이적 기록은 신규 이적 발생 시나리오에서
     * 삭제 및 재삽입 대상으로 사용한다.
     *
     * 나머지 과거 이적 기록은 반복 측정 과정에서도 유지한다.
     *
     * @param playerApiId 응답을 생성할 선수 API ID
     * @return API-Football 응답 형식의 JSON 문자열
     */
    private static String createResponse(Long playerApiId) {

        List<Long> teamApiIds = createTeamApiIds(playerApiId);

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
                                %s,
                                %s,
                                %s
                            ]
                        }
                    ]
                }
                """.formatted(
                playerApiId,
                playerApiId,
                createTransfer(
                        "2026-07-01",
                        "Loan",
                        teamApiIds.get(3),
                        teamApiIds.get(2)
                ),
                createTransfer(
                        "2024-07-01",
                        "Free",
                        teamApiIds.get(2),
                        teamApiIds.get(1)
                ),
                createTransfer(
                        "2022-07-01",
                        "Loan",
                        teamApiIds.get(1),
                        teamApiIds.get(0)
                )
        );
    }

    /**
     * API-Football 응답에 포함될 단일 이적 기록 JSON을 생성한다.
     *
     * 이적 날짜, 이적 유형, 영입 팀 및 방출 팀 정보를 포함한다.
     * 실제 DB 저장은 수행하지 않는다.
     *
     * @param date 이적 발생 날짜
     * @param type 이적 유형
     * @param inTeamApiId 영입 팀 API ID
     * @param outTeamApiId 방출 팀 API ID
     * @return 단일 이적 기록 JSON 문자열
     */
    private static String createTransfer(
            String date,
            String type,
            Long inTeamApiId,
            Long outTeamApiId
    ) {

        return """
                {
                    "date": "%s",
                    "type": "%s",
                    "teams": {
                        "in": %s,
                        "out": %s
                    }
                }
                """.formatted(
                date,
                type,
                createTeam(inTeamApiId),
                createTeam(outTeamApiId)
        );
    }

    /**
     * API-Football 응답에 포함될 가상의 팀 정보 JSON을 생성한다.
     *
     * 팀 API ID를 기반으로 팀 이름과 테스트용 로고 URL을 생성한다.
     * 동일한 팀 API ID에 대해서는 항상 동일한 정보를 반환한다.
     *
     * @param teamApiId 테스트용 팀 API ID
     * @return 팀 정보 JSON 문자열
     */
    private static String createTeam(Long teamApiId) {

        return """
                {
                    "id": %d,
                    "name": "Benchmark Team %d",
                    "logo": "https://example.com/teams/%d.png"
                }
                """.formatted(
                teamApiId,
                teamApiId,
                teamApiId
        );
    }
}