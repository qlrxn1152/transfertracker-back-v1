package com.dhoon.transfertracker.external.football.exception;

import com.dhoon.transfertracker.global.exception.BusinessException;

public class InvalidApiFootballResponseException extends BusinessException {

    public InvalidApiFootballResponseException() {
        super(ApiFootballErrorCode.INVALID_API_FOOTBALL_RESPONSE);
    }
}