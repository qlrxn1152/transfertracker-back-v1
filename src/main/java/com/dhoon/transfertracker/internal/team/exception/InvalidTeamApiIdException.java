package com.dhoon.transfertracker.internal.team.exception;

import com.dhoon.transfertracker.global.exception.BusinessException;

public class InvalidTeamApiIdException extends BusinessException {
    public InvalidTeamApiIdException() {
        super(TeamErrorCode.INVALID_TEAM_API_ID);
    }
}
