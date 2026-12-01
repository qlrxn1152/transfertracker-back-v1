package com.dhoon.transfertracker.external.football.dto.response;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
public record ApiFootballTeamPlayerResponse(
        Object errors,
        Integer results,
        List<ResponseItem> response
) {

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record ResponseItem(
            TeamData team,
            List<PlayerData> players
    ){}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record TeamData(
            Long id,
            String name,
            String logo
    ){}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record PlayerData(
            Long id,
            String name,
            Integer age,
            Integer number,
            String position,
            String photo
    ) {}

}
