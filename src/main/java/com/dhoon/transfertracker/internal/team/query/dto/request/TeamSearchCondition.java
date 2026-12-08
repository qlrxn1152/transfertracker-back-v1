package com.dhoon.transfertracker.internal.team.query.dto.request;

import com.dhoon.transfertracker.internal.team.domain.LeagueCode;
import jakarta.validation.constraints.Positive;

public record TeamSearchCondition(
        String keyword,
        LeagueCode leagueCode,
        @Positive Long teamId
) {
}
