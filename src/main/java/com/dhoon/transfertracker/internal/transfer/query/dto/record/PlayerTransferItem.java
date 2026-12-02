package com.dhoon.transfertracker.internal.transfer.query.dto.record;

import com.dhoon.transfertracker.internal.transfer.domain.Transfer;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

public record PlayerTransferItem(
        Long inTeamId,
        String inTeamName,

        Long outTeamId,
        String outTeamName,

        LocalDate date,
        String type
) {

    public static PlayerTransferItem create(Transfer transfer) {
        return new PlayerTransferItem(
                transfer.getInTeam().getId(),
                transfer.getInTeam().getDisplayName(),

                transfer.getOutTeam().getId(),
                transfer.getOutTeam().getDisplayName(),

                transfer.getTransferDate(),
                transfer.getTransferType()
        );
    }
}
