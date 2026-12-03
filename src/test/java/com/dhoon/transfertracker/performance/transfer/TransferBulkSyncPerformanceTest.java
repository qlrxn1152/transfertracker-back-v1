package com.dhoon.transfertracker.performance.transfer;

import com.dhoon.transfertracker.TransferTrackerApplication;
import com.dhoon.transfertracker.external.football.client.ApiFootballHttpClient;
import com.dhoon.transfertracker.external.football.config.ApiFootballConfig;
import com.dhoon.transfertracker.internal.player.domain.Player;
import com.dhoon.transfertracker.internal.player.repository.PlayerRepository;
import com.dhoon.transfertracker.internal.team.domain.Team;
import com.dhoon.transfertracker.internal.team.repository.TeamRepository;
import com.dhoon.transfertracker.internal.transfer.domain.Transfer;
import com.dhoon.transfertracker.internal.transfer.repository.TransferRepository;
import com.dhoon.transfertracker.internal.transfer.sync.config.TransferSyncExecutorConfig;
import com.dhoon.transfertracker.internal.transfer.sync.dto.record.BulkTransferSyncResult;
import com.dhoon.transfertracker.internal.transfer.sync.service.impl.TransferBulkSyncService;
import com.dhoon.transfertracker.internal.transfer.sync.service.impl.TransferSyncOrchestrationService;
import com.dhoon.transfertracker.internal.transfer.sync.service.impl.TransferSyncTxService;
import com.github.tomakehurst.wiremock.WireMockServer;
import lombok.extern.slf4j.Slf4j;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestClient;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.mysql.MySQLContainer;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

import static com.github.tomakehurst.wiremock.client.WireMock.*;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.options;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * WireMock과 실제 MySQL을 이용한 선수 이적 정보 동기화 성능 테스트.
 *
 * 테스트 시나리오:
 *
 * A. INITIAL_SYNC
 * - Player, Team, Transfer가 존재하지 않는 상태에서 최초 동기화
 *
 * C. RE_SYNC
 * - Player, Team, Transfer가 모두 존재하는 상태에서 재동기화
 *
 * D. NEW_TRANSFER_SYNC
 * - Player와 Team은 존재하고 일부 신규 Transfer만 저장
 *
 * 성능 측정 조건:
 * - 외부 API 고정 응답 지연: 300ms
 * - Player : Team : Transfer = 1 : 4 : 3
 * - Warm-up: 1회
 * - 본 측정: 3회
 * - Worker Thread: 1, 2, 4, 8, 16, 32개
 *
 * 기존 데이터의 PK와 주요 필드가 유지되는지 검증하며,
 * 반복 측정 이후에는 새롭게 추가된 Transfer만 삭제한다.
 *
 * Fixture 준비, Snapshot 생성, 결과 검증 및 데이터 복원은
 * 성능 측정 시간에 포함하지 않는다.
 */
@Slf4j
@DataJpaTest(showSql = false)
@Testcontainers
@ActiveProfiles({"test", "sync-benchmark"})
@ContextConfiguration(classes = TransferTrackerApplication.class)
@AutoConfigureTestDatabase(
        replace = AutoConfigureTestDatabase.Replace.NONE
)
@Import({
        TransferBulkSyncService.class,
        TransferSyncOrchestrationService.class,
        TransferSyncTxService.class,
        TransferSyncExecutorConfig.class,
        ApiFootballHttpClient.class,
        ApiFootballConfig.class,
        TransferBulkSyncPerformanceTest.RestClientTestConfig.class
})
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@Execution(ExecutionMode.SAME_THREAD)
class TransferBulkSyncPerformanceTest {

    private static final int API_DELAY_MILLIS = 300;

    private static final int WARM_UP_COUNT = 1;
    private static final int MEASUREMENT_COUNT = 3;

    private static final List<Integer> THREAD_COUNTS =
            List.of(1, 2, 4, 8, 16, 32);

    private static final LocalDate LATEST_TRANSFER_DATE =
            LocalDate.of(2026, 7, 1);

    /**
     * 기존 순차 처리 성능 테스트에서 측정한 평균 실행 시간.
     *
     * 선수 수와 신규 이적 발생 비율이 동일한 경우에만
     * 해당 Baseline을 성능 비교에 사용한다.
     */
    private static final Map<BenchmarkScenario, Double>
            SEQUENTIAL_BASELINES = Map.of(
            new BenchmarkScenario(10, 10), 3355.67,
            new BenchmarkScenario(50, 10), 16272.33,
            new BenchmarkScenario(100, 10), 32056.00,
            new BenchmarkScenario(100, 0), 32031.67,
            new BenchmarkScenario(100, 30), 31994.00,
            new BenchmarkScenario(100, 100), 32063.67
    );

    @Container
    static MySQLContainer mysql =
            new MySQLContainer("mysql:8.4");

    private static WireMockServer wireMockServer;

    private List<Long> playerApiIds = List.of();

    private int originalCorePoolSize;
    private int originalMaxPoolSize;

    @Autowired
    private TransferBulkSyncService bulkSyncService;

    @Autowired
    private PlayerRepository playerRepository;

    @Autowired
    private TeamRepository teamRepository;

    @Autowired
    private TransferRepository transferRepository;

    @Autowired
    @Qualifier("transferSyncExecutor")
    private ThreadPoolTaskExecutor transferSyncExecutor;


    // ================================================
    // Test Environment
    // ================================================

    /**
     * 테스트 전용 MySQL 및 WireMock 접속 정보를 설정한다.
     *
     * 실제 운영 DB 및 외부 API를 사용하지 않으며,
     * Flyway를 통해 실제 프로젝트의 DB 스키마를 생성한다.
     *
     * HikariCP 설정은 기존 테스트 Profile의 설정을 유지한다.
     */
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
                "football.api.base-url",
                () -> "http://127.0.0.1:18089"
        );

        registry.add(
                "football.api.key",
                () -> "test-api-key"
        );

        registry.add(
                "spring.jpa.show-sql",
                () -> "false"
        );

        registry.add(
                "spring.jpa.hibernate.ddl-auto",
                () -> "validate"
        );

        registry.add(
                "spring.flyway.enabled",
                () -> "true"
        );

        registry.add(
                "transfer.sync.executor.pool-size",
                () -> "4"
        );

        registry.add(
                "transfer.sync.executor.queue-capacity",
                () -> "100"
        );
    }


    /**
     * 실제 외부 API 서버를 대신할 WireMock 서버를 실행한다.
     *
     * 최대 32개의 Worker Thread가 동시에 HTTP 요청을 보내므로
     * WireMock 자체의 요청 처리 스레드 부족으로 인한 병목을
     * 줄이기 위해 Container Thread를 64개로 설정한다.
     *
     * API 응답 지연 시간은 기존 Baseline과 동일하게 유지한다.
     *
     * 성능 측정 시간에 포함되지 않는다.
     */
    @BeforeAll
    static void startWireMockServer() {

        wireMockServer = new WireMockServer(
                options()
                        .port(18089)
                        .bindAddress("127.0.0.1")
                        .containerThreads(64)
        );

        wireMockServer.start();
    }


    /**
     * 개별 테스트 실행 전 WireMock 상태와 Fixture 정보를 초기화한다.
     *
     * 테스트 종료 후 기존 Thread Pool 설정으로 복원하기 위해
     * 최초 CorePoolSize와 MaxPoolSize를 저장한다.
     */
    @BeforeEach
    void setUp() {

        wireMockServer.resetAll();

        playerApiIds = List.of();

        originalCorePoolSize =
                transferSyncExecutor.getCorePoolSize();

        originalMaxPoolSize =
                transferSyncExecutor.getMaxPoolSize();
    }


    /**
     * 개별 테스트 시나리오 종료 후 Fixture 데이터를 삭제하고
     * 변경된 Thread Pool 설정을 복원한다.
     *
     * 정상적인 반복 측정 사이에는 호출하지 않는다.
     */
    @AfterEach
    void cleanUp() {

        // Worker 작업이 남아 있다면 데이터 삭제를 수행하지 않는다.
        awaitExecutorIdle();

        try {

            deleteFixtureData();

        } finally {

            restoreExecutorConfiguration();
        }
    }


    /**
     * 전체 테스트 종료 후 WireMock 서버의 자원을 반환한다.
     */
    @AfterAll
    static void stopWireMockServer() {

        if (wireMockServer != null) {
            wireMockServer.stop();
        }
    }


    // ================================================
    // Scenario A : 최초 동기화
    // ================================================

    /**
     * 기존 Player, Team, Transfer가 존재하지 않는 상태에서
     * 병렬 최초 동기화가 정상적으로 수행되는지 확인한다.
     *
     * 기존 신규 데이터 저장 테스트를 유지하기 위한 시나리오이며,
     * Worker Thread 4개를 사용하여 단일 측정한다.
     */
    @ParameterizedTest(
            name = "신규 선수 {0}명 최초 동기화"
    )
    @ValueSource(ints = {10, 50, 100})
    @DisplayName("신규 선수의 이적 정보를 병렬로 최초 동기화한다")
    void parallelSyncPlayersTransfers(int playerCount) {

        // given
        configureThreadPoolSize(4);

        prepareFixture(playerCount);

        long playerCountBefore =
                playerRepository.count();

        long teamCountBefore =
                teamRepository.count();

        long transferCountBefore =
                transferRepository.count();

        // when
        BulkTransferSyncResult result =
                bulkSyncService.syncPlayersTransfers(playerApiIds);

        // then
        validateSyncResult(result, playerCount);

        assertThat(playerRepository.count())
                .isEqualTo(
                        playerCountBefore + playerCount
                );

        assertThat(teamRepository.count())
                .isEqualTo(
                        teamCountBefore
                                + playerCount
                                * TransferWireMockFixture.TEAMS_PER_PLAYER
                );

        assertThat(transferRepository.count())
                .isEqualTo(
                        transferCountBefore
                                + playerCount
                                * TransferWireMockFixture.TRANSFERS_PER_PLAYER
                );

        verifyExternalApiRequests(playerCount);

        printInitialSyncResult(4, result);
    }


    // ================================================
    // Scenario C, D : 기존 선수 및 팀 + 신규 이적
    // ================================================

    /**
     * 기존 선수와 팀에 대한 이적 정보 동기화 성능을 측정한다.
     *
     * 신규 이적 발생 비율 10%:
     * - Worker Thread 1, 2, 4, 8, 16, 32개 비교
     *
     * 신규 이적 발생 비율 0%, 30%, 100%:
     * - Worker Thread 4개를 사용하여 추가 비교
     *
     * 초기 데이터를 한 번만 생성하고,
     * 모든 Worker Thread 조건에서 동일한 기존 데이터를 사용한다.
     *
     * 각 측정 회차가 종료될 때 새롭게 INSERT된 Transfer만 삭제한다.
     *
     * @param playerCount 전체 동기화 대상 선수 수
     * @param newTransferRatio 신규 이적 발생 선수 비율
     */
    @ParameterizedTest(
            name = "선수 {0}명, 신규 이적 발생 비율 {1}%"
    )
    @CsvSource({
            "10, 10",
            "50, 10",
            "100, 10",
            "100, 0",
            "100, 30",
            "100, 100"
    })
    @DisplayName("Worker Thread 개수별 이적 동기화 성능을 측정한다")
    void parallelSyncNewTransfers(
            int playerCount,
            int newTransferRatio
    ) {

        // ============================================
        // Fixture Preparation
        // ============================================

        // 초기 Fixture는 Worker Thread 4개로 준비한다.
        // 준비 시간은 성능 측정에 포함하지 않는다.
        configureThreadPoolSize(4);

        prepareExistingData(playerCount);

        List<Long> targetPlayerApiIds =
                selectNewTransferTargets(newTransferRatio);

        int expectedNewTransferCount =
                targetPlayerApiIds.size();

        long expectedPlayerCount =
                playerRepository.count();

        long expectedTeamCount =
                teamRepository.count();

        long completeTransferCount =
                transferRepository.count();

        /*
         * 최초 Fixture에서 신규 이적에 해당하는 Transfer를 삭제하고,
         * 이후 생성되어야 하는 Transfer의 논리적 정보를 저장한다.
         *
         * 신규 Transfer의 PK는 회차마다 달라지므로
         * 선수, 팀, 날짜, 이적 유형을 기준으로 비교한다.
         */
        Set<TransferKey> expectedNewTransfers =
                deleteInitialTargetTransfers(targetPlayerApiIds);

        assertThat(expectedNewTransfers)
                .hasSize(expectedNewTransferCount);

        /*
         * 외부 API 호출 직전의 기존 데이터 상태를 저장한다.
         *
         * 이후 모든 Warm-up 및 본 측정에서 동일한 Snapshot을
         * 사용하여 기존 데이터 보존 여부를 검증한다.
         */
        DatabaseSnapshot baselineSnapshot =
                captureDatabaseSnapshot();

        long baselineTransferCount =
                completeTransferCount - expectedNewTransferCount;

        validateDatabaseCounts(
                expectedPlayerCount,
                expectedTeamCount,
                baselineTransferCount
        );

        List<Integer> threadCounts =
                newTransferRatio == 10
                        ? THREAD_COUNTS
                        : List.of(4);

        List<BenchmarkResult> benchmarkResults =
                new ArrayList<>();

        log.info(
                """

                ========== Benchmark Preparation ==========
                Player Count            : {}
                New Transfer Ratio      : {}%
                New Transfer Count      : {}
                Existing Player Count   : {}
                Existing Team Count     : {}
                Baseline Transfer Count : {}
                Complete Transfer Count : {}
                Worker Thread Counts    : {}
                ===========================================
                """,
                playerCount,
                newTransferRatio,
                expectedNewTransferCount,
                expectedPlayerCount,
                expectedTeamCount,
                baselineTransferCount,
                completeTransferCount,
                threadCounts
        );


        // ============================================
        // Worker Thread Benchmark
        // ============================================

        for (int threadCount : threadCounts) {

            configureThreadPoolSize(threadCount);

            List<Long> elapsedTimes =
                    new ArrayList<>();


            // ========================================
            // Warm-up
            // ========================================

            for (int i = 0; i < WARM_UP_COUNT; i++) {

                BulkTransferSyncResult result =
                        executeAndValidate(
                                playerCount,
                                baselineSnapshot,
                                expectedNewTransfers,
                                expectedPlayerCount,
                                expectedTeamCount,
                                baselineTransferCount
                        );

                log.info(
                        "[THREAD {}] [WARM-UP {}/{}] Elapsed: {}ms",
                        threadCount,
                        i + 1,
                        WARM_UP_COUNT,
                        result.elapsedMillis()
                );
            }


            // ========================================
            // Measurement
            // ========================================

            for (int i = 0; i < MEASUREMENT_COUNT; i++) {

                BulkTransferSyncResult result =
                        executeAndValidate(
                                playerCount,
                                baselineSnapshot,
                                expectedNewTransfers,
                                expectedPlayerCount,
                                expectedTeamCount,
                                baselineTransferCount
                        );

                elapsedTimes.add(
                        result.elapsedMillis()
                );

                log.info(
                        "[THREAD {}] [MEASUREMENT {}/{}] Elapsed: {}ms",
                        threadCount,
                        i + 1,
                        MEASUREMENT_COUNT,
                        result.elapsedMillis()
                );
            }


            // ========================================
            // Benchmark Summary
            // ========================================

            BenchmarkResult benchmarkResult =
                    createBenchmarkResult(
                            playerCount,
                            newTransferRatio,
                            threadCount,
                            elapsedTimes
                    );

            benchmarkResults.add(benchmarkResult);

            printBenchmarkSummary(
                    benchmarkResult,
                    expectedNewTransferCount
            );
        }


        // ============================================
        // Final Comparison
        // ============================================

        printFinalComparison(
                playerCount,
                newTransferRatio,
                benchmarkResults
        );
    }


    // ================================================
    // Executor Configuration
    // ================================================

    /**
     * Worker Thread 개수별 성능 측정을 위해
     * 실제 Executor의 CorePoolSize와 MaxPoolSize를 변경한다.
     *
     * 작업이 실행 중인 상태에서 Pool Size를 변경하지 않도록
     * Executor의 실행 작업 및 대기 작업이 없는지 확인한다.
     *
     * ThreadPoolExecutor는 CorePoolSize가 MaxPoolSize보다
     * 클 수 없으므로 증가와 감소 시 설정 순서를 구분한다.
     *
     * 성능 측정 시간에 포함되지 않는다.
     *
     * @param threadCount 변경할 Worker Thread 개수
     */
    private void configureThreadPoolSize(int threadCount) {

        assertThat(threadCount)
                .isPositive();

        awaitExecutorIdle();

        int currentMaxPoolSize =
                transferSyncExecutor.getMaxPoolSize();

        if (threadCount > currentMaxPoolSize) {

            // Pool Size 증가 시 MaxPoolSize부터 변경
            transferSyncExecutor.setMaxPoolSize(threadCount);
            transferSyncExecutor.setCorePoolSize(threadCount);

        } else {

            // Pool Size 감소 시 CorePoolSize부터 변경
            transferSyncExecutor.setCorePoolSize(threadCount);
            transferSyncExecutor.setMaxPoolSize(threadCount);
        }

        /*
         * Pool 크기를 줄인 경우 기존 Worker Thread들이
         * 정리될 때까지 기다린다.
         */
        awaitPoolSizeAtMost(threadCount);

        /*
         * Worker Thread를 미리 생성하여 최초 스레드 생성 비용이
         * 본 측정에 영향을 주는 것을 줄인다.
         */
        transferSyncExecutor.getThreadPoolExecutor()
                .prestartAllCoreThreads();

        assertThat(transferSyncExecutor.getCorePoolSize())
                .isEqualTo(threadCount);

        assertThat(transferSyncExecutor.getMaxPoolSize())
                .isEqualTo(threadCount);

        log.info(
                "[EXECUTOR CONFIGURATION] Core: {}, Max: {}, Queue Capacity: {}",
                transferSyncExecutor.getCorePoolSize(),
                transferSyncExecutor.getMaxPoolSize(),
                transferSyncExecutor.getQueueCapacity()
        );
    }


    /**
     * Executor에 실행 중인 작업과 대기 중인 작업이 없는 상태를 기다린다.
     *
     * Future 결과를 수집한 직후에도 Worker의 내부 작업 정리가
     * 아직 끝나지 않았을 수 있으므로 제한 시간 동안 확인한다.
     *
     * 다음 측정 회차의 초기화 과정과 이전 작업이 겹치는 것을
     * 방지하기 위한 Fixture 보조 메서드이다.
     */
    private void awaitExecutorIdle() {

        long deadline =
                System.nanoTime()
                        + TimeUnit.SECONDS.toNanos(10);

        while (transferSyncExecutor.getActiveCount() != 0
                || !transferSyncExecutor
                .getThreadPoolExecutor()
                .getQueue()
                .isEmpty()) {

            if (System.nanoTime() >= deadline) {

                throw new IllegalStateException(
                        "Executor did not become idle."
                );
            }

            sleepForExecutorState();
        }
    }


    /**
     * Pool Size 감소 후 기존 Worker Thread가 정리될 때까지 기다린다.
     *
     * 이전 측정에서 사용한 Worker 수가 다음 측정 조건에
     * 영향을 주는 것을 방지한다.
     *
     * @param expectedMaxPoolSize 예상 최대 Worker Thread 수
     */
    private void awaitPoolSizeAtMost(
            int expectedMaxPoolSize
    ) {

        long deadline =
                System.nanoTime()
                        + TimeUnit.SECONDS.toNanos(10);

        while (transferSyncExecutor.getPoolSize()
                > expectedMaxPoolSize) {

            if (System.nanoTime() >= deadline) {

                throw new IllegalStateException(
                        "Executor pool size did not decrease."
                );
            }

            sleepForExecutorState();
        }
    }


    /**
     * Executor 상태 확인 반복문이 CPU를 지속적으로 점유하지 않도록
     * 짧은 시간 동안 테스트 스레드를 대기시킨다.
     *
     * 성능 측정 시간에는 포함하지 않는다.
     */
    private void sleepForExecutorState() {

        try {

            Thread.sleep(10);

        } catch (InterruptedException e) {

            Thread.currentThread().interrupt();

            throw new IllegalStateException(
                    "Interrupted while waiting for executor.",
                    e
            );
        }
    }


    /**
     * 성능 테스트 종료 후 최초 Executor 설정으로 복원한다.
     *
     * Spring Context가 재사용되는 다른 테스트에 변경된
     * Thread Pool 설정이 영향을 주는 것을 방지한다.
     */
    private void restoreExecutorConfiguration() {

        if (originalMaxPoolSize
                > transferSyncExecutor.getMaxPoolSize()) {

            transferSyncExecutor.setMaxPoolSize(
                    originalMaxPoolSize
            );

            transferSyncExecutor.setCorePoolSize(
                    originalCorePoolSize
            );

        } else {

            transferSyncExecutor.setCorePoolSize(
                    originalCorePoolSize
            );

            transferSyncExecutor.setMaxPoolSize(
                    originalMaxPoolSize
            );
        }

        awaitPoolSizeAtMost(originalMaxPoolSize);
    }


    // ================================================
    // Fixture Preparation
    // ================================================

    /**
     * 성능 테스트에 사용할 선수 ID 및 WireMock 응답을 준비한다.
     *
     * 데이터 생성 조건:
     * - 선수당 고유한 팀 4개
     * - 선수당 이적 기록 3개
     * - 외부 API 고정 응답 지연 300ms
     *
     * 테스트용 API ID가 기존 DB 데이터와 충돌하지 않는지
     * 먼저 검증한다.
     *
     * 기존 데이터가 존재한다면 삭제하지 않고 테스트를 실패시킨다.
     *
     * 실제 DB 저장은 BulkSyncService 호출 시 수행된다.
     *
     * 성능 측정 시간에 포함되지 않는다.
     *
     * @param playerCount 동기화 대상 선수 수
     */
    private void prepareFixture(int playerCount) {

        List<Long> fixturePlayerApiIds =
                TransferWireMockFixture.createPlayerApiIds(
                        playerCount
                );

        validateFixtureIdsAreUnused(fixturePlayerApiIds);

        playerApiIds = fixturePlayerApiIds;

        TransferWireMockFixture.stubPlayerTransfers(
                wireMockServer,
                playerApiIds,
                API_DELAY_MILLIS
        );
    }


    /**
     * 테스트용 선수 및 팀 API ID가 기존 데이터와
     * 충돌하지 않는지 확인한다.
     *
     * 기존 데이터를 Fixture 데이터로 잘못 판단하여
     * 삭제하는 것을 방지하기 위한 사전 검증이다.
     *
     * DB 데이터를 변경하지 않는다.
     *
     * @param fixturePlayerApiIds 테스트용 선수 API ID 목록
     */
    private void validateFixtureIdsAreUnused(
            List<Long> fixturePlayerApiIds
    ) {

        for (Long playerApiId : fixturePlayerApiIds) {

            assertThat(
                    playerRepository.findByApiFootballId(
                            playerApiId
                    )
            )
                    .as("Fixture Player API ID: %s", playerApiId)
                    .isEmpty();

            List<Long> teamApiIds =
                    TransferWireMockFixture.createTeamApiIds(
                            playerApiId
                    );

            for (Long teamApiId : teamApiIds) {

                assertThat(
                        teamRepository.findByApiFootballId(
                                teamApiId
                        )
                )
                        .as("Fixture Team API ID: %s", teamApiId)
                        .isEmpty();
            }
        }
    }


    /**
     * 기존 BulkSyncService를 이용하여 최초 Fixture 데이터를 생성한다.
     *
     * Player : Team : Transfer = 1 : 4 : 3
     *
     * 예시:
     * 선수 100명
     * - Player: 100건
     * - Team: 400건
     * - Transfer: 300건
     *
     * Repository에서 데이터를 직접 생성하지 않고
     * 실제 동기화 서비스를 재사용한다.
     *
     * 최초 데이터 생성 과정의 실행 시간은
     * 최종 성능 측정 결과에 포함하지 않는다.
     *
     * @param playerCount 초기 생성 대상 선수 수
     */
    private void prepareExistingData(int playerCount) {

        prepareFixture(playerCount);

        long playerCountBefore =
                playerRepository.count();

        long teamCountBefore =
                teamRepository.count();

        long transferCountBefore =
                transferRepository.count();

        BulkTransferSyncResult result =
                bulkSyncService.syncPlayersTransfers(playerApiIds);

        validateSyncResult(result, playerCount);

        validateDatabaseCounts(
                playerCountBefore + playerCount,

                teamCountBefore
                        + playerCount
                        * TransferWireMockFixture.TEAMS_PER_PLAYER,

                transferCountBefore
                        + playerCount
                        * TransferWireMockFixture.TRANSFERS_PER_PLAYER
        );

        verifyExternalApiRequests(playerCount);

        awaitExecutorIdle();

        log.info(
                "[FIXTURE PREPARATION COMPLETE] Player Count: {}, Elapsed: {}ms",
                playerCount,
                result.elapsedMillis()
        );
    }


    // ================================================
    // New Transfer Target
    // ================================================

    /**
     * 신규 이적 기록이 발생할 대상 선수를 선택한다.
     *
     * 동일한 실험 조건을 유지하기 위해 무작위 선택 대신
     * 선수 API ID 목록의 앞에서부터 지정된 비율만큼 선택한다.
     *
     * 예시:
     * - 선수 100명, 신규 이적 비율 10% -> 10명
     * - 선수 100명, 신규 이적 비율 0% -> 0명
     *
     * DB 데이터를 변경하지 않는다.
     *
     * 성능 측정 시간에 포함되지 않는다.
     *
     * @param newTransferRatio 신규 이적 발생 선수 비율
     * @return 신규 이적 발생 대상 선수 API ID 목록
     */
    private List<Long> selectNewTransferTargets(
            int newTransferRatio
    ) {

        if (newTransferRatio < 0
                || newTransferRatio > 100) {

            throw new IllegalArgumentException(
                    "newTransferRatio must be between 0 and 100."
            );
        }

        int targetCount =
                playerApiIds.size() * newTransferRatio / 100;

        return playerApiIds.stream()
                .limit(targetCount)
                .toList();
    }


    /**
     * 최초 Fixture에서 신규 이적 대상 Transfer를 삭제한다.
     *
     * 삭제 대상:
     * - 선택된 선수의 2026-07-01 Transfer
     *
     * 유지 대상:
     * - 기존 Player
     * - 기존 Team
     * - 선택되지 않은 선수의 모든 Transfer
     * - 선택된 선수의 과거 Transfer
     *
     * 삭제 대상 Transfer의 논리적 정보를 저장하여
     * 이후 동기화에서 정확한 데이터가 INSERT되는지 검증한다.
     *
     * 최초 Baseline Snapshot을 생성하기 전에 한 번만 실행한다.
     *
     * 성능 측정 시간에 포함되지 않는다.
     *
     * @param targetPlayerApiIds 신규 이적 발생 대상 선수 목록
     * @return 이후 동기화에서 생성되어야 하는 Transfer 정보
     */
    private Set<TransferKey> deleteInitialTargetTransfers(
            List<Long> targetPlayerApiIds
    ) {

        Set<TransferKey> expectedTransfers =
                new HashSet<>();

        for (Long playerApiId : targetPlayerApiIds) {

            Player player =
                    playerRepository.findByApiFootballId(
                            playerApiId
                    ).orElseThrow();

            List<Transfer> transfers =
                    transferRepository
                            .findPlayerTransfersWithDetail(
                                    player.getId()
                            );

            List<Transfer> latestTransfers =
                    transfers.stream()
                            .filter(transfer ->
                                    LATEST_TRANSFER_DATE.equals(
                                            transfer.getTransferDate()
                                    )
                            )
                            .toList();

            assertThat(latestTransfers)
                    .as(
                            "PlayerApiId %s의 신규 이적 대상",
                            playerApiId
                    )
                    .hasSize(1);

            Transfer targetTransfer =
                    latestTransfers.getFirst();

            expectedTransfers.add(
                    createTransferKey(targetTransfer)
            );

            transferRepository.delete(targetTransfer);
        }

        return Set.copyOf(expectedTransfers);
    }


    // ================================================
    // Database Snapshot
    // ================================================

    /**
     * 테스트 대상 Player, Team, Transfer의 현재 상태를 저장한다.
     *
     * JPA Entity 객체 자체를 저장하지 않고,
     * 비교에 필요한 값을 불변 Record로 변환한다.
     *
     * 검증 항목:
     * - Player PK, API ID, 표시 이름
     * - Team PK, API ID, 표시 이름
     * - Transfer PK
     * - Transfer의 선수 및 팀 연관관계
     * - 이적 날짜 및 이적 유형
     *
     * 이를 통해 기존 데이터의 개수만 동일한 것이 아니라
     * 기존 레코드의 PK와 주요 필드도 유지되는지 검증한다.
     *
     * 성능 측정 시간에 포함되지 않는다.
     *
     * @return 현재 Fixture 데이터 Snapshot
     */
    private DatabaseSnapshot captureDatabaseSnapshot() {

        Map<Long, PlayerSnapshot> players =
                new HashMap<>();

        Map<Long, TeamSnapshot> teams =
                new HashMap<>();

        Map<Long, TransferSnapshot> transfers =
                new HashMap<>();

        for (Long playerApiId : playerApiIds) {

            Player player =
                    playerRepository.findByApiFootballId(
                            playerApiId
                    ).orElseThrow();

            PlayerSnapshot playerSnapshot =
                    new PlayerSnapshot(
                            player.getId(),
                            player.getApiFootballId(),
                            player.getDisplayName()
                    );

            players.put(
                    player.getId(),
                    playerSnapshot
            );

            List<Long> teamApiIds =
                    TransferWireMockFixture.createTeamApiIds(
                            playerApiId
                    );

            for (Long teamApiId : teamApiIds) {

                Team team =
                        teamRepository.findByApiFootballId(
                                teamApiId
                        ).orElseThrow();

                TeamSnapshot teamSnapshot =
                        new TeamSnapshot(
                                team.getId(),
                                team.getApiFootballId(),
                                team.getDisplayName()
                        );

                teams.put(
                        team.getId(),
                        teamSnapshot
                );
            }

            List<Transfer> playerTransfers =
                    transferRepository
                            .findPlayerTransfersWithDetail(
                                    player.getId()
                            );

            for (Transfer transfer : playerTransfers) {

                TransferSnapshot transferSnapshot =
                        new TransferSnapshot(
                                transfer.getId(),
                                createTransferKey(transfer)
                        );

                transfers.put(
                        transfer.getId(),
                        transferSnapshot
                );
            }
        }

        return new DatabaseSnapshot(
                Map.copyOf(players),
                Map.copyOf(teams),
                Map.copyOf(transfers)
        );
    }


    /**
     * Transfer의 PK를 제외한 논리적 이적 정보를 생성한다.
     *
     * 신규 Transfer는 매 회차 삭제 및 재삽입되므로
     * Auto Increment에 의해 PK가 변경될 수 있다.
     *
     * 따라서 동일한 신규 이적 기록인지 비교할 때는
     * 선수, 영입 팀, 방출 팀, 날짜, 유형을 사용한다.
     *
     * @param transfer 비교 대상 Transfer Entity
     * @return Transfer의 논리적 식별 정보
     */
    private TransferKey createTransferKey(
            Transfer transfer
    ) {

        return new TransferKey(
                transfer.getPlayer().getId(),
                transfer.getInTeam().getId(),
                transfer.getOutTeam().getId(),
                transfer.getTransferDate(),
                String.valueOf(transfer.getTransferType())
        );
    }


    /**
     * 동기화 전후의 Snapshot을 비교하여 기존 데이터가
     * 삭제되거나 수정되지 않았는지 검증한다.
     *
     * Player와 Team은 Snapshot 전체가 동일해야 한다.
     *
     * Transfer는 신규 데이터가 추가될 수 있으므로
     * 기존 Transfer의 PK 및 주요 필드가 유지되는지 확인한다.
     *
     * @param baselineSnapshot 최초 성능 측정 직전 Snapshot
     * @param currentSnapshot 동기화 완료 후 Snapshot
     */
    private void validateExistingDataPreserved(
            DatabaseSnapshot baselineSnapshot,
            DatabaseSnapshot currentSnapshot
    ) {

        assertThat(currentSnapshot.players())
                .as("기존 Player 데이터 유지 여부")
                .isEqualTo(
                        baselineSnapshot.players()
                );

        assertThat(currentSnapshot.teams())
                .as("기존 Team 데이터 유지 여부")
                .isEqualTo(
                        baselineSnapshot.teams()
                );

        for (Map.Entry<Long, TransferSnapshot> entry
                : baselineSnapshot.transfers().entrySet()) {

            Long transferId =
                    entry.getKey();

            TransferSnapshot expectedTransfer =
                    entry.getValue();

            assertThat(
                    currentSnapshot.transfers().get(transferId)
            )
                    .as(
                            "기존 Transfer ID %s 유지 여부",
                            transferId
                    )
                    .isEqualTo(expectedTransfer);
        }
    }


    // ================================================
    // Execute & Validate
    // ================================================

    /**
     * 실제 선수 이적 동기화를 실행하고 측정 전후 상태를 검증한다.
     *
     * 실행 전:
     * - DB 데이터 개수 검증
     * - Baseline Snapshot과 현재 Snapshot 비교
     * - WireMock 요청 기록 초기화
     *
     * 실행:
     * - BulkSyncService 호출
     * - 외부 API 요청 및 DB 트랜잭션 수행
     *
     * 실행 후:
     * - 모든 선수의 성공 여부 검증
     * - 외부 API 호출 횟수 검증
     * - 기존 데이터 보존 여부 검증
     * - 신규 Transfer의 개수 및 내용 검증
     * - 신규 INSERT된 Transfer만 삭제
     * - 최초 Baseline 상태로 복원됐는지 검증
     *
     * BulkSyncService 내부의 elapsedMillis만 측정값으로 사용한다.
     *
     * @return 동기화 실행 결과
     */
    private BulkTransferSyncResult executeAndValidate(
            int playerCount,
            DatabaseSnapshot baselineSnapshot,
            Set<TransferKey> expectedNewTransfers,
            long expectedPlayerCount,
            long expectedTeamCount,
            long baselineTransferCount
    ) {

        // ============================================
        // Before Sync
        // ============================================

        awaitExecutorIdle();

        validateDatabaseCounts(
                expectedPlayerCount,
                expectedTeamCount,
                baselineTransferCount
        );

        assertThat(captureDatabaseSnapshot())
                .as("동기화 직전 Baseline 상태")
                .isEqualTo(baselineSnapshot);

        // Stubbing은 유지하고 이전 HTTP 요청 기록만 초기화
        wireMockServer.resetRequests();


        // ============================================
        // Actual Performance Measurement
        // ============================================

        BulkTransferSyncResult result =
                bulkSyncService.syncPlayersTransfers(playerApiIds);


        // ============================================
        // After Sync
        // ============================================

        validateSyncResult(result, playerCount);

        awaitExecutorIdle();

        validateDatabaseCounts(
                expectedPlayerCount,
                expectedTeamCount,
                baselineTransferCount
                        + expectedNewTransfers.size()
        );

        verifyExternalApiRequests(playerCount);

        DatabaseSnapshot currentSnapshot =
                captureDatabaseSnapshot();

        validateExistingDataPreserved(
                baselineSnapshot,
                currentSnapshot
        );

        List<TransferSnapshot> insertedTransfers =
                findNewlyInsertedTransfers(
                        baselineSnapshot,
                        currentSnapshot
                );

        validateNewlyInsertedTransfers(
                insertedTransfers,
                expectedNewTransfers
        );


        // ============================================
        // Restore Baseline
        // ============================================

        deleteNewlyInsertedTransfers(
                insertedTransfers
        );

        validateDatabaseCounts(
                expectedPlayerCount,
                expectedTeamCount,
                baselineTransferCount
        );

        assertThat(captureDatabaseSnapshot())
                .as("신규 Transfer 삭제 후 Baseline 복원 여부")
                .isEqualTo(baselineSnapshot);

        return result;
    }


    /**
     * 동기화 전후 Transfer PK 목록을 비교하여
     * 새롭게 INSERT된 Transfer만 식별한다.
     *
     * 기존 Transfer의 PK는 삭제 대상에 포함하지 않는다.
     *
     * DB 데이터를 변경하지 않는다.
     *
     * @param baselineSnapshot 동기화 이전 Snapshot
     * @param currentSnapshot 동기화 이후 Snapshot
     * @return 새롭게 INSERT된 Transfer Snapshot 목록
     */
    private List<TransferSnapshot> findNewlyInsertedTransfers(
            DatabaseSnapshot baselineSnapshot,
            DatabaseSnapshot currentSnapshot
    ) {

        return currentSnapshot.transfers()
                .entrySet()
                .stream()
                .filter(entry ->
                        !baselineSnapshot.transfers()
                                .containsKey(entry.getKey())
                )
                .map(Map.Entry::getValue)
                .toList();
    }


    /**
     * 동기화 과정에서 새롭게 INSERT된 Transfer가
     * 최초 Fixture에서 제거했던 신규 이적 정보와 일치하는지 검증한다.
     *
     * 신규 Transfer의 PK가 달라지는 것은 허용하지만,
     * 선수, 팀, 이적 날짜, 유형은 정확히 일치해야 한다.
     *
     * @param insertedTransfers 새롭게 INSERT된 Transfer 목록
     * @param expectedNewTransfers 예상 신규 이적 정보
     */
    private void validateNewlyInsertedTransfers(
            List<TransferSnapshot> insertedTransfers,
            Set<TransferKey> expectedNewTransfers
    ) {

        assertThat(insertedTransfers)
                .as("신규 INSERT된 Transfer 개수")
                .hasSize(expectedNewTransfers.size());

        Set<TransferKey> actualNewTransfers =
                insertedTransfers.stream()
                        .map(TransferSnapshot::key)
                        .collect(Collectors.toSet());

        assertThat(actualNewTransfers)
                .as("신규 INSERT된 Transfer 정보")
                .isEqualTo(expectedNewTransfers);
    }


    /**
     * 해당 측정 회차에서 새롭게 INSERT된 Transfer만 삭제한다.
     *
     * 삭제 기준:
     * - 현재 Snapshot에는 존재하지만
     * - 최초 Baseline Snapshot에는 존재하지 않는 Transfer PK
     *
     * 기존 Player, Team, Transfer에는 영향을 주지 않는다.
     *
     * 날짜만을 기준으로 삭제하지 않고 실제 신규 INSERT된
     * Transfer의 PK를 사용하여 삭제한다.
     *
     * 성능 측정 시간에 포함되지 않는다.
     *
     * @param insertedTransfers 신규 INSERT된 Transfer 목록
     */
    private void deleteNewlyInsertedTransfers(
            List<TransferSnapshot> insertedTransfers
    ) {

        List<Long> insertedTransferIds =
                insertedTransfers.stream()
                        .map(TransferSnapshot::id)
                        .toList();

        if (insertedTransferIds.isEmpty()) {
            return;
        }

        transferRepository.deleteAllById(
                insertedTransferIds
        );
    }


    // ================================================
    // Common Validation
    // ================================================

    /**
     * 현재 DB의 Player, Team, Transfer 개수가
     * 예상 상태와 일치하는지 검증한다.
     *
     * 성능 측정 시간에 포함되지 않는다.
     */
    private void validateDatabaseCounts(
            long expectedPlayerCount,
            long expectedTeamCount,
            long expectedTransferCount
    ) {

        assertThat(playerRepository.count())
                .as("Player Count")
                .isEqualTo(expectedPlayerCount);

        assertThat(teamRepository.count())
                .as("Team Count")
                .isEqualTo(expectedTeamCount);

        assertThat(transferRepository.count())
                .as("Transfer Count")
                .isEqualTo(expectedTransferCount);
    }


    /**
     * BulkSyncService의 최종 동기화 결과를 검증한다.
     *
     * 실패한 작업을 제외하고 성능을 측정하면
     * 잘못된 성능 개선 결과를 얻을 수 있으므로
     * 모든 동기화 작업이 성공해야 한다.
     *
     * 성능 측정 시간에 포함되지 않는다.
     */
    private void validateSyncResult(
            BulkTransferSyncResult result,
            int playerCount
    ) {

        assertThat(result.requestedCount())
                .isEqualTo(playerCount);

        assertThat(result.targetCount())
                .isEqualTo(playerCount);

        assertThat(result.successCount())
                .isEqualTo(playerCount);

        assertThat(result.failCount())
                .isZero();

        assertThat(result.duplicateCount())
                .isZero();

        assertThat(result.failedPlayerApiIds())
                .isEmpty();

        assertThat(result.elapsedMillis())
                .isGreaterThanOrEqualTo(0L);
    }


    /**
     * WireMock에 기록된 전체 HTTP 요청 횟수와
     * 개별 선수의 HTTP 요청 횟수를 검증한다.
     *
     * 각 선수에 대해 정확히 한 번의 외부 API 호출이
     * 발생해야 한다.
     *
     * 병렬 처리 과정에서 발생할 수 있는 중복 호출 및
     * 호출 누락을 검증하기 위한 메서드이다.
     *
     * 성능 측정 시간에 포함되지 않는다.
     */
    private void verifyExternalApiRequests(
            int playerCount
    ) {

        wireMockServer.verify(
                playerCount,
                getRequestedFor(
                        urlPathEqualTo("/transfers")
                )
        );

        for (Long playerApiId : playerApiIds) {

            wireMockServer.verify(
                    1,
                    getRequestedFor(
                            urlPathEqualTo("/transfers")
                    ).withQueryParam(
                            "player",
                            equalTo(playerApiId.toString())
                    )
            );
        }
    }


    // ================================================
    // Fixture Cleanup
    // ================================================

    /**
     * 개별 성능 테스트 종료 후 전체 Fixture 데이터를 삭제한다.
     *
     * 삭제 순서:
     * 1. Transfer
     * 2. Player
     * 3. Team
     *
     * 전체 DB 데이터를 삭제하는 것이 아니라
     * 해당 테스트에서 생성한 API ID에 대응하는 데이터만 삭제한다.
     *
     * 반복 측정 사이에는 절대 호출하지 않는다.
     *
     * 반복 측정 사이의 데이터 복원은
     * deleteNewlyInsertedTransfers()에서 담당한다.
     *
     * 성능 측정 시간에 포함되지 않는다.
     */
    private void deleteFixtureData() {

        for (Long playerApiId : playerApiIds) {

            playerRepository.findByApiFootballId(
                    playerApiId
            ).ifPresent(player -> {

                List<Transfer> transfers =
                        transferRepository
                                .findPlayerTransfersWithDetail(
                                        player.getId()
                                );

                transferRepository.deleteAll(transfers);

                playerRepository.delete(player);
            });
        }

        for (Long playerApiId : playerApiIds) {

            List<Long> teamApiIds =
                    TransferWireMockFixture.createTeamApiIds(
                            playerApiId
                    );

            for (Long teamApiId : teamApiIds) {

                teamRepository.findByApiFootballId(
                        teamApiId
                ).ifPresent(teamRepository::delete);
            }
        }
    }


    // ================================================
    // Benchmark Result
    // ================================================

    /**
     * 동일한 선수 수, 신규 이적 비율, Worker Thread 조건에서
     * 측정한 실행 시간을 집계한다.
     *
     * Warm-up 결과는 포함하지 않는다.
     *
     * 집계 항목:
     * - 평균
     * - 중앙값
     * - 최소값
     * - 최대값
     * - 초당 선수 처리량
     * - 기존 순차 처리 대비 Speedup
     * - 기존 순차 처리 대비 실행 시간 감소율
     */
    private BenchmarkResult createBenchmarkResult(
            int playerCount,
            int newTransferRatio,
            int threadCount,
            List<Long> elapsedTimes
    ) {

        List<Long> sortedElapsedTimes =
                elapsedTimes.stream()
                        .sorted()
                        .toList();

        double averageMillis =
                elapsedTimes.stream()
                        .mapToLong(Long::longValue)
                        .average()
                        .orElseThrow();

        double medianMillis =
                calculateMedian(sortedElapsedTimes);

        long minMillis =
                sortedElapsedTimes.getFirst();

        long maxMillis =
                sortedElapsedTimes.getLast();

        double throughput =
                averageMillis > 0
                        ? playerCount
                        / (averageMillis / 1000.0)
                        : 0.0;

        Double sequentialBaseline =
                SEQUENTIAL_BASELINES.get(
                        new BenchmarkScenario(
                                playerCount,
                                newTransferRatio
                        )
                );

        double speedup =
                sequentialBaseline != null
                        && averageMillis > 0
                        ? sequentialBaseline / averageMillis
                        : Double.NaN;

        double reductionRate =
                sequentialBaseline != null
                        ? (1 - averageMillis
                        / sequentialBaseline) * 100
                        : Double.NaN;

        return new BenchmarkResult(
                playerCount,
                newTransferRatio,
                threadCount,
                List.copyOf(elapsedTimes),
                averageMillis,
                medianMillis,
                minMillis,
                maxMillis,
                throughput,
                sequentialBaseline,
                speedup,
                reductionRate
        );
    }


    /**
     * 최초 동기화 단일 성능 측정 결과를 출력한다.
     *
     * 최초 동기화는 C, D 시나리오와 분리하여 기록한다.
     */
    private void printInitialSyncResult(
            int threadCount,
            BulkTransferSyncResult result
    ) {

        double elapsedSeconds =
                result.elapsedMillis() / 1000.0;

        double throughput =
                elapsedSeconds > 0
                        ? result.successCount() / elapsedSeconds
                        : 0.0;

        log.info(
                """

                ========== Initial Transfer Sync ==========
                Scenario            : INITIAL_SYNC
                Execution Type      : EXECUTOR
                Worker Thread Count : {}
                Player Count        : {}
                API Delay           : {} ms
                Transfers / Player  : {}
                Success Count       : {}
                Fail Count          : {}
                Elapsed Time        : {} ms
                Throughput          : {} players/sec
                ===========================================
                """,
                threadCount,
                result.targetCount(),
                API_DELAY_MILLIS,
                TransferWireMockFixture.TRANSFERS_PER_PLAYER,
                result.successCount(),
                result.failCount(),
                result.elapsedMillis(),
                formatDouble(throughput)
        );
    }


    /**
     * 특정 Worker Thread 개수에서 수행한
     * Warm-up 제외 반복 측정 결과를 출력한다.
     *
     * 기존 순차 처리 Baseline과 동일한 선수 수 및
     * 신규 이적 발생 비율을 기준으로 개선율을 계산한다.
     */
    private void printBenchmarkSummary(
            BenchmarkResult result,
            int newTransferCount
    ) {

        String scenario =
                newTransferCount == 0
                        ? "RE_SYNC"
                        : "NEW_TRANSFER_SYNC";

        log.info(
                """

                ========== Transfer Sync Benchmark Summary ==========
                Scenario                : {}
                Execution Type          : EXECUTOR
                Worker Thread Count     : {}
                Player Count            : {}
                New Transfer Ratio      : {}%
                New Transfer Count      : {}
                Transfers / Player      : {}
                API Delay               : {} ms
                Warm-up Count           : {}
                Measurement Count       : {}

                Measurement Results     : {} ms

                Average Time            : {} ms
                Median Time             : {} ms
                Min Time                : {} ms
                Max Time                : {} ms
                Throughput              : {} players/sec
                Success Rate            : 100%

                Sequential Baseline     : {} ms
                Speedup                 : {}x
                Time Reduction          : {}%
                =====================================================
                """,
                scenario,
                result.threadCount(),
                result.playerCount(),
                result.newTransferRatio(),
                newTransferCount,
                TransferWireMockFixture.TRANSFERS_PER_PLAYER,
                API_DELAY_MILLIS,
                WARM_UP_COUNT,
                MEASUREMENT_COUNT,
                result.elapsedTimes(),
                formatDouble(result.averageMillis()),
                formatDouble(result.medianMillis()),
                result.minMillis(),
                result.maxMillis(),
                formatDouble(result.throughput()),
                result.sequentialBaseline() != null
                        ? formatDouble(result.sequentialBaseline())
                        : "N/A",
                formatDouble(result.speedup()),
                formatDouble(result.reductionRate())
        );
    }


    /**
     * 하나의 테스트 시나리오에서 측정한 Worker Thread별
     * 성능 결과를 한 번에 비교할 수 있도록 출력한다.
     *
     * 기존 순차 처리 대비 개선율과 함께,
     * 동일한 Executor 구현의 Worker Thread 1개 대비
     * Speedup도 추가로 계산한다.
     *
     * 이를 통해 과거 Baseline과의 비교뿐만 아니라
     * 현재 측정 환경 내부에서의 비교도 가능하도록 한다.
     */
    private void printFinalComparison(
            int playerCount,
            int newTransferRatio,
            List<BenchmarkResult> benchmarkResults
    ) {

        Double executorSingleThreadBaseline =
                benchmarkResults.stream()
                        .filter(result ->
                                result.threadCount() == 1
                        )
                        .map(BenchmarkResult::averageMillis)
                        .findFirst()
                        .orElse(null);

        StringBuilder builder =
                new StringBuilder();

        builder.append(
                "\n==================== Final Benchmark Comparison ====================\n"
        );

        builder.append("Player Count       : ")
                .append(playerCount)
                .append("\n");

        builder.append("New Transfer Ratio : ")
                .append(newTransferRatio)
                .append("%\n");

        builder.append(
                "---------------------------------------------------------------------\n"
        );

        builder.append(
                String.format(
                        Locale.ROOT,
                        "%-8s %12s %12s %12s %12s %12s%n",
                        "Threads",
                        "Avg(ms)",
                        "Players/sec",
                        "Speedup",
                        "Reduction",
                        "vs 1 Worker"
                )
        );

        builder.append(
                "---------------------------------------------------------------------\n"
        );

        for (BenchmarkResult result : benchmarkResults) {

            double executorSpeedup =
                    executorSingleThreadBaseline != null
                            && result.averageMillis() > 0
                            ? executorSingleThreadBaseline
                            / result.averageMillis()
                            : Double.NaN;

            builder.append(
                    String.format(
                            Locale.ROOT,
                            "%-8d %12s %12s %12s %12s %12s%n",
                            result.threadCount(),
                            formatDouble(result.averageMillis()),
                            formatDouble(result.throughput()),
                            formatDouble(result.speedup()),
                            formatDouble(result.reductionRate())
                                    + "%",
                            formatDouble(executorSpeedup)
                    )
            );
        }

        builder.append(
                "=====================================================================\n"
        );

        log.info("{}", builder);
    }


    /**
     * 오름차순으로 정렬된 실행 시간 목록의 중앙값을 계산한다.
     */
    private double calculateMedian(
            List<Long> sortedElapsedTimes
    ) {

        int size =
                sortedElapsedTimes.size();

        int middle =
                size / 2;

        if (size % 2 == 0) {

            return sortedElapsedTimes.get(middle - 1) / 2.0
                    + sortedElapsedTimes.get(middle) / 2.0;
        }

        return sortedElapsedTimes.get(middle);
    }


    /**
     * 성능 측정 수치를 소수점 이하 두 자리로 출력한다.
     *
     * 비교 대상 Baseline이 존재하지 않는 경우 N/A를 반환한다.
     */
    private String formatDouble(double value) {

        if (!Double.isFinite(value)) {
            return "N/A";
        }

        return String.format(
                Locale.ROOT,
                "%.2f",
                value
        );
    }


    // ================================================
    // Snapshot Records
    // ================================================

    /**
     * 기존 Player의 PK와 주요 필드를 비교하기 위한 Snapshot.
     */
    private record PlayerSnapshot(
            Long id,
            Long apiFootballId,
            String displayName
    ) {
    }


    /**
     * 기존 Team의 PK와 주요 필드를 비교하기 위한 Snapshot.
     */
    private record TeamSnapshot(
            Long id,
            Long apiFootballId,
            String displayName
    ) {
    }


    /**
     * Transfer PK를 제외한 논리적 이적 정보.
     *
     * 동일한 Transfer가 새롭게 INSERT됐는지 검증할 때 사용한다.
     */
    private record TransferKey(
            Long playerId,
            Long inTeamId,
            Long outTeamId,
            LocalDate transferDate,
            String transferType
    ) {
    }


    /**
     * 기존 Transfer의 PK 및 논리적 이적 정보를 보존한다.
     */
    private record TransferSnapshot(
            Long id,
            TransferKey key
    ) {
    }


    /**
     * 특정 시점의 Fixture 데이터 상태를 저장한다.
     *
     * 각 Entity의 PK를 Map의 Key로 사용하여
     * 기존 데이터 변경 및 신규 INSERT 여부를 확인한다.
     */
    private record DatabaseSnapshot(
            Map<Long, PlayerSnapshot> players,
            Map<Long, TeamSnapshot> teams,
            Map<Long, TransferSnapshot> transfers
    ) {
    }


    // ================================================
    // Benchmark Records
    // ================================================

    /**
     * 선수 수와 신규 이적 발생 비율을 조합하여
     * 기존 순차 처리 Baseline을 식별한다.
     */
    private record BenchmarkScenario(
            int playerCount,
            int newTransferRatio
    ) {
    }


    /**
     * 특정 Worker Thread 개수에 대한 성능 측정 결과를 저장한다.
     */
    private record BenchmarkResult(
            int playerCount,
            int newTransferRatio,
            int threadCount,
            List<Long> elapsedTimes,
            double averageMillis,
            double medianMillis,
            long minMillis,
            long maxMillis,
            double throughput,
            Double sequentialBaseline,
            double speedup,
            double reductionRate
    ) {
    }


    // ================================================
    // Test Configuration
    // ================================================

    /**
     * JPA Slice Test에서 실제 HTTP 통신에 필요한
     * RestClient.Builder Bean을 제공한다.
     */
    @TestConfiguration(proxyBeanMethods = false)
    static class RestClientTestConfig {

        @Bean
        RestClient.Builder restClientBuilder() {

            return RestClient.builder();
        }
    }
}