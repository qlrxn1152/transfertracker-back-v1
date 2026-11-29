package com.dhoon.transfertracker.external.football.exception;

import com.dhoon.transfertracker.global.exception.BusinessException;

public class ApiFootballResponseException extends BusinessException {

    public ApiFootballResponseException() {
        super(ApiFootballErrorCode.API_FOOTBALL_RESPONSE_ERROR);
    }
}