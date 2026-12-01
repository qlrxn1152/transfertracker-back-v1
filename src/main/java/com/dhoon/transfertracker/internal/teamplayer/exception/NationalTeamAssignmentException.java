package com.dhoon.transfertracker.internal.teamplayer.exception;

import com.dhoon.transfertracker.global.exception.BusinessException;

public class NationalTeamAssignmentException extends BusinessException {
    public NationalTeamAssignmentException() {
        super(TeamPlayerErrorCode.NATIONAL_TEAM_ASSIGNMENT_NOT_ALLOWED);
    }
}
