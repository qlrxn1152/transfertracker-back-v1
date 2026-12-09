package com.dhoon.transfertracker.internal.sync.transfer.dto.record;

import com.dhoon.transfertracker.external.football.dto.response.ApiFootballPlayerTransfersResponse;

import java.time.LocalDate;

public record PlayerTransferSyncData(
        LocalDate date,
        String type,
        PlayerTransferTeamSyncData inTeam,
        PlayerTransferTeamSyncData outTeam
) {

    public static PlayerTransferSyncData create(ApiFootballPlayerTransfersResponse.TransferData transferData) {

        return new PlayerTransferSyncData(
                LocalDate.parse(transferData.date()),
                transferData.type(),
                PlayerTransferTeamSyncData.create(transferData.teams().in()),
                PlayerTransferTeamSyncData.create(transferData.teams().out())
        );
    }

}
