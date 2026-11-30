package com.dhoon.transfertracker.internal.team.domain;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Stream;

@Getter
@RequiredArgsConstructor
public enum LeagueCode {

    // 국내 리그
    EPL(39L),
    LA_LIGA(140L),
    BUNDESLIGA(78L),
    SERIE_A(135L),
    LIGUE_1(61L),
    K_LEAGUE(292L),

    // 유럽 주요 리그 및 J리그
    PRIMEIRA_LIGA(94L),
    EREDIVISIE(88L),
    BELGIAN_PRO_LEAGUE(144L),
    SUPER_LIG(203L),
    AUSTRIAN_BUNDESLIGA(218L),
    SWISS_SUPER_LEAGUE(207L),
    SCOTTISH_PREMIERSHIP(179L),
    GREEK_SUPER_LEAGUE(197L),
    CZECH_LIGA(345L),
    DANISH_SUPERLIGA(119L),
    ELITESERIEN(103L),
    ALLSVENSKAN(113L),
    J_LEAGUE(98L),

    // 유럽 클럽 대항전
    CHAMPIONS_LEAGUE(2L),
    EUROPA_LEAGUE(3L),
    CONFERENCE_LEAGUE(848L),

    // 국내 컵대회
    FA_CUP(45L),
    EFL_CUP(48L),

    // 국가대표 대회
    WORLD_CUP(1L);

    private final long apiFootballLeagueId;

    public static LeagueCode fromApiFootballLeagueId(
            Long leagueApiId
    ) {

        for (LeagueCode leagueCode : values()) {

            if (Objects.equals(
                    leagueCode.getApiFootballLeagueId(),
                    leagueApiId
            )) {
                return leagueCode;
            }
        }

        throw new IllegalArgumentException(
                "Invalid League API ID: " + leagueApiId
        );
    }

    public static Optional<LeagueCode> findByApiFootballLeagueId(
            Long leagueApiId
    ) {

        return Arrays.stream(values())
                .filter(leagueCode -> Objects.equals(
                        leagueCode.getApiFootballLeagueId(),
                        leagueApiId
                ))
                .findFirst();
    }

    /**
     * Extended domestic leagues use the canonical LeagueCode in addition to
     * their collection grouping, so existing team/fixture/player queries all
     * see the same league assignment.
     */
    public static Optional<LeagueCode> fromCollectionLeague(
            TeamCollectionLeague collectionLeague
    ) {

        if (collectionLeague == null) {
            return Optional.empty();
        }

        return findByApiFootballLeagueId(
                collectionLeague.getApiFootballLeagueId()
        );
    }

    public static Stream<LeagueCode> automaticSyncTargets() {

        return Arrays.stream(values())
                .filter(LeagueCode::isAutomaticSyncTarget);
    }

    public int resolveSeason(LocalDate date) {

        int year = date.getYear();

        return switch (this) {

            case K_LEAGUE, J_LEAGUE, ELITESERIEN, ALLSVENSKAN -> year;

            case WORLD_CUP -> throw new IllegalStateException(
                    "월드컵은 대회 시즌 정보를 조회해야 합니다."
            );

            default -> date.getMonthValue() < 7
                    ? year - 1
                    : year;
        };
    }

    public static boolean isSupported(Long leagueApiId) {

        return Arrays.stream(values())
                .anyMatch(league ->
                        Objects.equals(
                                league.getApiFootballLeagueId(),
                                leagueApiId
                        )
                );
    }

    public boolean isDomesticLeague() {

        return switch (this) {
            case EPL, LA_LIGA, BUNDESLIGA,
                 SERIE_A, LIGUE_1, K_LEAGUE,
                 PRIMEIRA_LIGA, EREDIVISIE, BELGIAN_PRO_LEAGUE,
                 SUPER_LIG, AUSTRIAN_BUNDESLIGA, SWISS_SUPER_LEAGUE,
                 SCOTTISH_PREMIERSHIP, GREEK_SUPER_LEAGUE, CZECH_LIGA,
                 DANISH_SUPERLIGA, ELITESERIEN, ALLSVENSKAN, J_LEAGUE -> true;

            default -> false;
        };
    }

    private boolean isAutomaticSyncTarget() {

        return switch (this) {

            case EPL, LA_LIGA, BUNDESLIGA,
                 SERIE_A, LIGUE_1, K_LEAGUE,
                 PRIMEIRA_LIGA, EREDIVISIE,
                 BELGIAN_PRO_LEAGUE, SUPER_LIG,
                 AUSTRIAN_BUNDESLIGA, SWISS_SUPER_LEAGUE,
                 SCOTTISH_PREMIERSHIP, GREEK_SUPER_LEAGUE,
                 CZECH_LIGA, DANISH_SUPERLIGA,
                 ELITESERIEN, ALLSVENSKAN, J_LEAGUE,
                 CHAMPIONS_LEAGUE, EUROPA_LEAGUE,
                 CONFERENCE_LEAGUE, FA_CUP, EFL_CUP,
                 WORLD_CUP -> true;

            default -> false;
        };
    }
}
