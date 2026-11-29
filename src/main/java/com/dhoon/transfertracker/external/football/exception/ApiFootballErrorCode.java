package com.dhoon.transfertracker.external.football.exception;

import com.dhoon.transfertracker.global.exception.ErrorCode;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

@Getter
@RequiredArgsConstructor
public enum ApiFootballErrorCode implements ErrorCode {

    API_FOOTBALL_RESPONSE_ERROR(
            HttpStatus.BAD_GATEWAY,
            "API_FOOTBALL_RESPONSE_ERROR",
            "외부 축구 API에서 오류가 발생했습니다."
    ),

    INVALID_API_FOOTBALL_RESPONSE(
            HttpStatus.BAD_GATEWAY,
            "INVALID_API_FOOTBALL_RESPONSE",
            "외부 축구 API의 응답 데이터가 올바르지 않습니다."
    );

    private final HttpStatus status;
    private final String code;
    private final String message;

}
