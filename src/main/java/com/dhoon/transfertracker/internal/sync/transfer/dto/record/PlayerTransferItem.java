package com.dhoon.transfertracker.internal.sync.transfer.dto.record;

import com.dhoon.transfertracker.internal.team.domain.Team;
import com.dhoon.transfertracker.internal.transfer.domain.Transfer;

import java.time.LocalDate;

public record PlayerTransferItem(
        Long inTeamId,
        String inTeamName,
        String inTeamLogoUrl,

        Long outTeamId,
        String outTeamName,
        String outTeamLogoUrl,

        String transferType,
        LocalDate transferDate
) {

    public static PlayerTransferItem create(Transfer transfer) {

        Team inTeam = transfer.getInTeam();
        Team outTeam = transfer.getOutTeam();

        return new PlayerTransferItem(
                inTeam.getId(),
                inTeam.getDisplayName(),
                "https://media.api-sports.io/football/teams/" + inTeam.getApiFootballId() + ".png",

                outTeam.getId(),
                outTeam.getDisplayName(),
                "https://media.api-sports.io/football/teams/" + outTeam.getApiFootballId() + ".png",

                transfer.getTransferType(),
                transfer.getTransferDate()
        );
    }
}
