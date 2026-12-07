package com.dhoon.transfertracker.external.football.client;

import com.dhoon.transfertracker.external.football.dto.response.ApiFootballPlayerResponse;
import com.dhoon.transfertracker.external.football.dto.response.ApiFootballPlayerTransfersResponse;
import com.dhoon.transfertracker.external.football.dto.response.ApiFootballTeamPlayerResponse;
import com.dhoon.transfertracker.external.football.dto.response.ApiFootballTeamResponse;
import com.dhoon.transfertracker.external.football.exception.ApiFootballResponseException;
import com.dhoon.transfertracker.external.football.exception.InvalidApiFootballResponseException;
import com.dhoon.transfertracker.internal.player.domain.PlayerRankingType;
import com.dhoon.transfertracker.internal.team.domain.LeagueCode;
import com.dhoon.transfertracker.etc.monitoring.ExternalApiMetrics;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.JsonNode;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.*;

@Slf4j
@Component
public class ApiFootballHttpClient {

    private final RestClient footballRestClient;
    private final ObjectProvider<ExternalApiMetrics> externalApiMetricsProvider;

    public ApiFootballHttpClient(
            @Qualifier("footballRestClient") RestClient footballRestClient,
            ObjectProvider<ExternalApiMetrics> externalApiMetricsProvider
    ) {
        this.footballRestClient = footballRestClient;
        this.externalApiMetricsProvider = externalApiMetricsProvider;
    }

    // Player
    public ApiFootballPlayerResponse.PlayerData callExternalPlayerApi(Long playerApiId) {
        return record("player_profile", () -> {
            ApiFootballPlayerResponse response = footballRestClient.get()
                    .uri(uriBuilder -> uriBuilder
                            .path("/players")
                            .path("/profiles")
                            .queryParam("player", playerApiId)
                            .build()
                    )
                    .retrieve()
                    .body(ApiFootballPlayerResponse.class);

            return validatePlayerResponse(response, playerApiId);
        });
    }

    private ApiFootballPlayerResponse.PlayerData validatePlayerResponse(ApiFootballPlayerResponse response, Long playerApiId) {
        if (response == null) {
            throw new InvalidApiFootballResponseException();
        }

        validateApiErrors(response.errors());

        if (response.response() == null || response.response().size() != 1) {
            throw new InvalidApiFootballResponseException();
        }



        ApiFootballPlayerResponse.ResponseItem item = response.response().getFirst();

        if (item == null || item.player() == null) {
            throw new InvalidApiFootballResponseException();
        }

        ApiFootballPlayerResponse.PlayerData player = item.player();

        if (player.id() == null || player.id() <= 0 || !player.id().equals(playerApiId)
                || player.name() == null || player.name().isBlank() || player.name().strip().equalsIgnoreCase("null")) {
            throw new InvalidApiFootballResponseException();
        }

        return player;
    }


    // Team
    public ApiFootballTeamResponse.TeamData callExternalTeamApi(Long teamApiId) {

        return record("team_profile", () -> {
            ApiFootballTeamResponse response = footballRestClient.get()
                    .uri(uriBuilder -> uriBuilder
                            .path("/teams")
                            .queryParam("id", teamApiId)
                            .build()
                    )
                    .retrieve()
                    .body(ApiFootballTeamResponse.class);

            return validateTeamResponse(response, teamApiId);
        });
    }

    // 단일 팀 정보
    private ApiFootballTeamResponse.TeamData validateTeamResponse(ApiFootballTeamResponse response, Long teamApiId) {
        if (response == null) {
            throw new InvalidApiFootballResponseException();
        }
        validateApiErrors(response.errors());

        if (response.response() == null || response.response().size() != 1) {
            throw new InvalidApiFootballResponseException();
        }

        ApiFootballTeamResponse.ResponseItem item =
                response.response().getFirst();

        if (item == null || item.team() == null) {
            throw new InvalidApiFootballResponseException();
        }

        ApiFootballTeamResponse.TeamData team = item.team();

        if (team.id() == null || team.id() <= 0 || !team.id().equals(teamApiId)
                || team.name() == null || team.name().isBlank() || team.name().strip().equalsIgnoreCase("null")) {
            throw new InvalidApiFootballResponseException();
        }

        return team;
    }



    public ApiFootballTeamPlayerResponse.ResponseItem callExternalTeamSquadApi(Long teamApiId) {
        return record("team_players", () -> {
            ApiFootballTeamPlayerResponse response = footballRestClient.get()
                    .uri(uriBuilder -> uriBuilder
                            .path("/players")
                            .path("/squads")
                            .queryParam("team", teamApiId)
                            .build()
                    )
                    .retrieve()
                    .body(ApiFootballTeamPlayerResponse.class);

            return validateTeamPlayerResponse(response, teamApiId);
        });
    }

    private ApiFootballTeamPlayerResponse.ResponseItem validateTeamPlayerResponse(ApiFootballTeamPlayerResponse response, Long teamApiId) {
        if (response == null) {
            throw new InvalidApiFootballResponseException();
        }
        validateApiErrors(response.errors());

        if (response.response() == null || response.response().size() != 1) {
            throw new InvalidApiFootballResponseException();
        }

        ApiFootballTeamPlayerResponse.ResponseItem item = response.response().getFirst();

        validateSquadTeamData(item, teamApiId);
        validateSquadPlayerData(item);

        return item;
    }

    private void validateSquadTeamData(ApiFootballTeamPlayerResponse.ResponseItem item, Long teamApiId) {
        if (item == null || item.team() == null) {
            throw new InvalidApiFootballResponseException();
        }

        ApiFootballTeamPlayerResponse.TeamData team = item.team();

        // logo 검사는 추후에 필요하면 추가
        if (team.id() == null || team.id() <= 0 || !team.id().equals(teamApiId)
                || team.name() == null || team.name().isBlank() || team.name().strip().equalsIgnoreCase("null")) {
            throw new InvalidApiFootballResponseException();
        }
    }

    private void validateSquadPlayerData(ApiFootballTeamPlayerResponse.ResponseItem item) {
        List<ApiFootballTeamPlayerResponse.PlayerData> players = item.players();

        if ( players == null || players.isEmpty()) {
            throw new InvalidApiFootballResponseException();
        }

        Set<Long> playerIds = new HashSet<>();

        for (ApiFootballTeamPlayerResponse.PlayerData player : players) {

            if (player == null || player.id() == null || player.id() <= 0
                    || player.name() == null || player.name().isBlank() || player.name().strip().equalsIgnoreCase("null")) {
                throw new InvalidApiFootballResponseException();
            }


            if (!playerIds.add(player.id())) {
                throw new InvalidApiFootballResponseException();
            }
        }

    }



    // ======================================

    public List<ApiFootballTeamResponse.TeamData> callExternalLeagueTeamsApi(LeagueCode leagueCode, Integer season) {
        return record("league_teams", () -> {
            ApiFootballTeamResponse response = footballRestClient.get()
                    .uri(uriBuilder -> uriBuilder
                            .path("/teams")
                            .queryParam("league", leagueCode.getApiFootballLeagueId())
                            .queryParam("season", season)
                            .build()
                    )
                    .retrieve()
                    .body(ApiFootballTeamResponse.class);

            return validateLeagueTeamsResponse(response);
        });
    }



    private List<ApiFootballTeamResponse.TeamData> validateLeagueTeamsResponse(ApiFootballTeamResponse response) {
        validateResponse(response);

        Set<Long> teamApiIds = new HashSet<>();

        List<ApiFootballTeamResponse.TeamData> teams = new ArrayList<>();

        for (ApiFootballTeamResponse.ResponseItem item : response.response()) {
            ApiFootballTeamResponse.TeamData team = validateTeamData(item);

            if (!teamApiIds.add(team.id())) {
                throw new InvalidApiFootballResponseException();
            }

            teams.add(team);
        }

        return teams;
    }

    private void validateResponse(ApiFootballTeamResponse response) {
        if (response == null) {
            throw new InvalidApiFootballResponseException();
        }

        validateApiErrors(response.errors());

        if (response.response() == null || response.response().isEmpty()) {
            throw new InvalidApiFootballResponseException();
        }
    }

    private ApiFootballTeamResponse.TeamData validateTeamData(ApiFootballTeamResponse.ResponseItem item) {
        if (item == null || item.team() == null) {
            throw new InvalidApiFootballResponseException();
        }

        ApiFootballTeamResponse.TeamData team = item.team();

        if (team.id() == null || team.id() <= 0
                || team.name() == null || team.name().isBlank()) {
            throw new InvalidApiFootballResponseException();
        }

        return team;
    }





    public ApiFootballPlayerTransfersResponse.ResponseItem callExternalPlayerTransferApi(Long playerApiId) {

        return record("player_transfers", () -> {
            ApiFootballPlayerTransfersResponse response = footballRestClient.get()
                    .uri(uriBuilder -> uriBuilder
                            .path("/transfers")
                            .queryParam("player", playerApiId)
                            .build()
                    )
                    .retrieve()
                    .body(ApiFootballPlayerTransfersResponse.class);

            return validatePlayerTransfersResponse(response, playerApiId);
        });
    }



    private ApiFootballPlayerTransfersResponse.ResponseItem validatePlayerTransfersResponse(ApiFootballPlayerTransfersResponse response, Long playerApiId) {
        if (response == null) {
            throw new InvalidApiFootballResponseException();
        }

        validateApiErrors(response.errors());

        if (response.response() == null || response.response().size() != 1) {
            throw new InvalidApiFootballResponseException();
        }

        ApiFootballPlayerTransfersResponse.ResponseItem item = response.response().getFirst();

        if (item == null || item.player() == null || item.transfers() == null) {
            throw new InvalidApiFootballResponseException();
        }

        validatePlayerTransfersPlayerData(item.player(), playerApiId);

        if (item.transfers().isEmpty()) {
            log.debug(
                    "선수의 이적 기록이 존재하지 않습니다. playerApiId={}",
                    playerApiId
            );
            return item;
        }
        validatePlayerTransfersTransferData(item.transfers());

        return item;
    }

    private void validatePlayerTransfersTransferData(List<ApiFootballPlayerTransfersResponse.TransferData> playerTransfersDatas) {
        for (ApiFootballPlayerTransfersResponse.TransferData playerTransfersData : playerTransfersDatas) {

            if (playerTransfersData == null) {
                throw new InvalidApiFootballResponseException();
            }

            String transferDate = playerTransfersData.date();

            String transferType = playerTransfersData.type();

            if (transferDate == null ||
                    transferType == null || transferType.isBlank() || transferType.strip().equalsIgnoreCase("null")
            ) {
                throw new InvalidApiFootballResponseException();
            }

            try {
                LocalDate.parse(transferDate);
            } catch (DateTimeParseException e) {
                throw new InvalidApiFootballResponseException();
            }

            if (playerTransfersData.teams() == null) {
                throw new  InvalidApiFootballResponseException();
            }

            ApiFootballPlayerTransfersResponse.TransferTeams transferTeamsDatas = playerTransfersData.teams();

            if (transferTeamsDatas.in() == null || transferTeamsDatas.out() == null) {
                throw new InvalidApiFootballResponseException();
            }

            ApiFootballPlayerTransfersResponse.TeamData inTeam = transferTeamsDatas.in();
            ApiFootballPlayerTransfersResponse.TeamData outTeam = transferTeamsDatas.out();

            validatePlayerTransfersTeamData(inTeam);
            validatePlayerTransfersTeamData(outTeam);
        }


    }

    private void validatePlayerTransfersPlayerData(ApiFootballPlayerTransfersResponse.PlayerData playerData, Long playerApiId) {
        if (playerData.id() == null || playerData.id() <= 0 || !Objects.equals(playerData.id(), playerApiId) ||
                playerData.name() == null || playerData.name().isBlank() || playerData.name().strip().equalsIgnoreCase("null")
        ) {
            throw new InvalidApiFootballResponseException();
        }
    }


    private void validatePlayerTransfersTeamData(ApiFootballPlayerTransfersResponse.TeamData teamData) {

        if (teamData.id() == null || teamData.id() <= 0) {
            throw new InvalidApiFootballResponseException();
        }

        if (teamData.name() == null || teamData.name().isBlank() || teamData.name().strip().equalsIgnoreCase("null"))
        {
            throw new InvalidApiFootballResponseException();
        }

    }


    private void validateApiErrors(Object errors) {
        switch (errors) {
            case List<?> list -> {
                if (!list.isEmpty()) {
                    throw new ApiFootballResponseException();
                }
            }

            case Map<?, ?> map -> {
                if (!map.isEmpty()) {
                    throw new ApiFootballResponseException();
                }
            }

            case null, default ->
                    throw new InvalidApiFootballResponseException();
        }
    }












    //===============================================================================//


    public JsonNode callExternalTeamTransfersApi(Long teamIdApiId) {
        return record("team_transfers", () -> footballRestClient.get()
                .uri(uriBuilder -> uriBuilder
                        .path("/transfers")
                        .queryParam("team", teamIdApiId)
                        .build()
                )
                .retrieve()
                .body(JsonNode.class));
    }



























    // ===================================================================== //

    public List<JsonNode> searchPlayerProfiles(String surname) {
        if (surname == null || surname.strip().length() < 3 || surname.length() > 100) return List.of();
        return record("player_profile_search", () -> {
            JsonNode node = footballRestClient.get()
                    .uri(builder -> builder.path("/players/profiles").queryParam("search", surname.strip()).build())
                    .retrieve().body(JsonNode.class);
            if (node == null || !node.isObject()) throw new InvalidApiFootballResponseException();
            var errors = node.path("errors");
            if ((!errors.isArray() && !errors.isObject()) || errors.size() != 0)
                throw new InvalidApiFootballResponseException();
            var response = node.path("response");
            // Never select a unique match from an incomplete result set.
            if (!response.isArray() || !node.path("paging").path("total").isIntegralNumber()
                    || node.path("paging").path("total").asInt() > 1 || response.size() > 250) return List.of();
            List<JsonNode> result = new ArrayList<>();
            Set<Long> ids = new HashSet<>();
            for (var item : response) {
                var player = item.path("player");
                var id = player.path("id");
                if (!player.isObject() || !id.isIntegralNumber() || !id.canConvertToLong()
                        || id.asLong() <= 0 || !ids.add(id.asLong())
                        || !player.path("name").isString() || player.path("name").asString().isBlank())
                    throw new InvalidApiFootballResponseException();
                result.add(player);
            }
            return List.copyOf(result);
        });
    }

    public record PlayerProfilePage(int currentPage, int totalPages, List<JsonNode> players) {}

    public PlayerProfilePage callExternalPlayerProfilePage(int page) {
        if (page < 1) throw new IllegalArgumentException("page must be positive");
        return record("player_profile_page", () -> {
            JsonNode node = footballRestClient.get()
                    .uri(builder -> builder.path("/players/profiles").queryParam("page", page).build())
                    .retrieve().body(JsonNode.class);
            if (node == null || !node.isObject()) throw new InvalidApiFootballResponseException();
            JsonNode errors = node.get("errors");
            if (errors == null || (!errors.isArray() && !errors.isObject())) throw new InvalidApiFootballResponseException();
            if (errors.size() != 0) throw new ApiFootballResponseException();
            JsonNode paging = node.path("paging");
            JsonNode current = paging.path("current");
            JsonNode total = paging.path("total");
            JsonNode response = node.path("response");
            if (!current.isIntegralNumber() || !current.canConvertToInt() || current.asInt() != page
                    || !total.isIntegralNumber() || !total.canConvertToInt() || total.asInt() < page
                    || !response.isArray() || response.size() == 0 || response.size() > 250) {
                throw new InvalidApiFootballResponseException();
            }
            List<JsonNode> players = new ArrayList<>();
            Set<Long> ids = new HashSet<>();
            for (JsonNode item : response) {
                JsonNode player = item.path("player");
                JsonNode id = player.path("id");
                if (!player.isObject() || !id.isIntegralNumber() || !id.canConvertToLong()
                        || id.asLong() <= 0 || !ids.add(id.asLong())
                        || !player.path("name").isString() || player.path("name").asString().isBlank()) {
                    throw new InvalidApiFootballResponseException();
                }
                players.add(player);
            }
            return new PlayerProfilePage(page, total.asInt(), List.copyOf(players));
        });
    }







    public JsonNode callExternalLeagueTeamsApi(
            Long leagueApiId,
            Integer season
    ) {
        return record("league_teams", () -> footballRestClient.get()
                .uri(uriBuilder -> uriBuilder
                        .path("/teams")
                        .queryParam("league", leagueApiId)
                        .queryParam("season", season)
                        .build()
                )
                .retrieve()
                .body(JsonNode.class));
    }


    ///  ====================================================

    // 특정 리그의 특정 시즌 경기들 조회
    public JsonNode callExternalLeagueFixturesApi(LeagueCode leagueCode, Integer season) {
        return record("league_fixtures", () -> footballRestClient.get()
                .uri(uriBuilder -> uriBuilder
                        .path("/fixtures")
                        .queryParam("league", leagueCode.getApiFootballLeagueId())
                        .queryParam("season", season)
                        .build()
                )
                .retrieve()
                .body(JsonNode.class)
        );
    }

    // 진행중인 경기들
    public JsonNode callExternalLiveFixturesApi() {
        return record("live_fixtures", () -> footballRestClient.get()
                .uri(uriBuilder -> uriBuilder
                        .path("/fixtures")
                        .queryParam("live", "all")
                        .build()
                )
                .retrieve()
                .body(JsonNode.class));
    }

    // 경기 상세
    public JsonNode callExternalFixtureApi(Long fixtureApiId) {
        return record("fixture_detail", () -> footballRestClient.get()
                .uri(uriBuilder -> uriBuilder
                        .path("/fixtures")
                        .queryParam("id", fixtureApiId)
                        .build()
                )
                .retrieve()
                .body(JsonNode.class));
    }

    public JsonNode callExternalFixtureEventApi(Long fixtureApiId) {
        return record("fixture_events", () -> footballRestClient.get()
                .uri(uriBuilder -> uriBuilder
                        .path("/fixtures")
                        .path("/events")
                        .queryParam("fixture", fixtureApiId)
                        .build()
                )
                .retrieve()
                .body(JsonNode.class));
    }

    public JsonNode callExternalFixtureLineupApi(Long fixtureApiId) {
        return record("fixture_lineups", () -> footballRestClient.get()
                .uri(uriBuilder -> uriBuilder
                        .path("/fixtures")
                        .path("/lineups")
                        .queryParam("fixture", fixtureApiId)
                        .build()
                )
                .retrieve()
                .body(JsonNode.class));
    }

    public JsonNode callExternalLeagueStandingApi(Long leagueApiId, Integer season) {
        return record("league_standings", () -> footballRestClient.get()
                .uri(uriBuilder -> uriBuilder
                        .path("/standings")
                        .queryParam("league", leagueApiId)
                        .queryParam("season", season)
                        .build()
                )
                .retrieve()
                .body(JsonNode.class));
    }

    public JsonNode callExternalFixtureStatisticsApi(Long fixtureApiId) {
        return record("fixture_statistics", () -> footballRestClient.get().uri(b -> b.path("/fixtures/statistics").queryParam("fixture", fixtureApiId).build()).retrieve().body(JsonNode.class));
    }
    public JsonNode callExternalFixturePlayerStatisticsApi(Long fixtureApiId) {
        return record("fixture_player_statistics", () -> footballRestClient.get().uri(b -> b.path("/fixtures/players").queryParam("fixture", fixtureApiId).build()).retrieve().body(JsonNode.class));
    }
    public JsonNode callExternalPlayerSeasonStatisticsApi(Long playerApiId, Integer season) {
        return record("player_season_statistics", () -> footballRestClient.get().uri(b -> b.path("/players").queryParam("id", playerApiId).queryParam("season", season).build()).retrieve().body(JsonNode.class));
    }
    public JsonNode callExternalPlayerRankingApi(Long leagueApiId, Integer season, PlayerRankingType type) {
        String path = type == PlayerRankingType.GOALS ? "/players/topscorers" : "/players/topassists";
        return record("player_rankings", () -> footballRestClient.get().uri(b -> b.path(path).queryParam("league", leagueApiId).queryParam("season", season).build()).retrieve().body(JsonNode.class));
    }
    public JsonNode callExternalLeaguePlayerSeasonStatisticsApi(Long leagueApiId, Integer season, Integer page) {
        return record("league_player_season_statistics", () -> footballRestClient.get().uri(b -> b.path("/players").queryParam("league", leagueApiId).queryParam("season", season).queryParam("page", page).build()).retrieve().body(JsonNode.class));
    }

    public JsonNode callExternalCompetitionSeasonApi(
            Long leagueApiId
    ) {
        return record("competition_seasons", () -> footballRestClient.get()
                .uri(uriBuilder -> uriBuilder
                        .path("/leagues")
                        .queryParam("id", leagueApiId)
                        .build()
                )
                .retrieve()
                .body(JsonNode.class));
    }








    private <T> T record(String operation, java.util.function.Supplier<T> call) {
        ExternalApiMetrics metrics = externalApiMetricsProvider.getIfAvailable();
        return metrics == null ? call.get() : metrics.record("api_football", operation, call);
    }





}
