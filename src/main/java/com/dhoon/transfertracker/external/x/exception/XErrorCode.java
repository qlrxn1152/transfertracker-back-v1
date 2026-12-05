package com.dhoon.transfertracker.external.x.exception;

import com.dhoon.transfertracker.global.exception.ErrorCode;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

@RequiredArgsConstructor
@Getter
public enum XErrorCode implements ErrorCode {

    X_RESPONSE_ERROR(
            HttpStatus.BAD_GATEWAY,
            "X_RESPONSE_ERROR",
            "X API에서 오류가 발생했습니다."
    ),

    INVALID_X_RESPONSE(
            HttpStatus.BAD_GATEWAY,
            "INVALID_X_RESPONSE",
            "X API의 응답 데이터가 올바르지 않습니다."
    );

    private final HttpStatus status;
    private final String code;
    private final String message;

}
