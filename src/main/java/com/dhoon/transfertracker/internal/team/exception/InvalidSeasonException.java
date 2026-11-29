package com.dhoon.transfertracker.internal.team.exception;

import com.dhoon.transfertracker.global.exception.BusinessException;

public class InvalidSeasonException extends BusinessException {
    public InvalidSeasonException() {
        super(TeamErrorCode.INVALID_SEASON);
    }
}
