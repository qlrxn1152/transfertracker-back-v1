package com.dhoon.transfertracker.external.football.dto.response;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
public record ApiFootballPlayerTransfersResponse(
        Object errors,
        Integer results,
        List<ResponseItem> response
) {

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record ResponseItem(
            PlayerData player,
            List<TransferData> transfers
    ) { }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record PlayerData(
            Long id,
            String name
    ){}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record TransferData(
            String date,
            String type,
            TransferTeams teams
    ){}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record TransferTeams(
            TeamData in,
            TeamData out
    ){}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record TeamData(
            Long id,
            String name,
            String logo
    ){}


}
