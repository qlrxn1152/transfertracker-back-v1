package com.dhoon.transfertracker.internal.transfer.query.dto.record;

import com.dhoon.transfertracker.internal.player.domain.Player;
import com.dhoon.transfertracker.internal.team.domain.Team;
import com.dhoon.transfertracker.internal.transfer.domain.Transfer;

import java.time.LocalDate;

public record TransferDetail(
        Long transferId,

        Long playerId,
        String playerName,
        String playerPhotoUrl,

        Long inTeamId,
        String inTeamName,
        String inTeamPhotoUrl,

        Long outTeamId,
        String outTeamName,
        String outTeamPhotoUrl,

        LocalDate date,
        String type
) {

    public static TransferDetail create(Transfer transfer) {

        Player player = transfer.getPlayer();
        Team inTeam = transfer.getInTeam();
        Team outTeam = transfer.getOutTeam();

        return new TransferDetail(
                transfer.getId(),

                player.getId(),
                player.getDisplayName(),
                "https://media.api-sports.io/football/players/" + player.getApiFootballId() + ".png",

                inTeam.getId(),
                inTeam.getDisplayName(),
                "https://media.api-sports.io/football/teams/" + inTeam.getApiFootballId() + ".png",

                outTeam.getId(),
                outTeam.getDisplayName(),
                "https://media.api-sports.io/football/teams/" + outTeam.getApiFootballId() + ".png",

                transfer.getTransferDate(),
                transfer.getTransferType()
        );
    }
}
