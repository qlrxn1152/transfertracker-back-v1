package com.dhoon.transfertracker.external.football.dto.response;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
public record ApiFootballPlayerResponse (
        Object errors,
        Integer results,
        List<ResponseItem> response
) {

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record ResponseItem(
            PlayerData player
    ) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record PlayerData(
            Long id,
            String name,
            String firstname,
            String lastname
    ) {}
}