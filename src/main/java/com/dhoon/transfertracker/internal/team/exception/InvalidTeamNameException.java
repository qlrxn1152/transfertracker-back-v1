package com.dhoon.transfertracker.internal.team.exception;

import com.dhoon.transfertracker.global.exception.BusinessException;

public class InvalidTeamNameException extends BusinessException {
    public InvalidTeamNameException() {
        super(TeamErrorCode.INVALID_TEAM_NAME);
    }
}
