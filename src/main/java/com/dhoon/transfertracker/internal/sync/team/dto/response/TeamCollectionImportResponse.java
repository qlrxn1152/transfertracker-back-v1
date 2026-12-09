package com.dhoon.transfertracker.internal.sync.team.dto.response;

public record TeamCollectionImportResponse(
        int receivedCount,
        int createdCount,
        int updatedCount,
        int skippedNationalTeamCount
) {
}
