package com.dhoon.transfertracker.internal.sync.transfer.dto.record;


import com.dhoon.transfertracker.external.football.dto.response.ApiFootballPlayerTransfersResponse;

public record PlayerTransferTeamSyncData(
        Long teamId,
        String teamName,
        String teamLogoUrl
) {

    public static PlayerTransferTeamSyncData create(ApiFootballPlayerTransfersResponse.TeamData teamData) {
        return new PlayerTransferTeamSyncData(
                teamData.id(),
                teamData.name(),
                "https://media.api-sports.io/football/teams/" + teamData.id() + ".png"
        );
    }

}
