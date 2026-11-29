package com.dhoon.transfertracker.external.football.dto.response;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
public record ApiFootballTeamResponse(
        Object errors,
        Integer results,
        List<ResponseItem> response
) {

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record ResponseItem(TeamData team) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record TeamData(Long id, String name, String country, Boolean national) { }
}
