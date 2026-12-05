package com.dhoon.transfertracker.internal.core.exception;

import com.dhoon.transfertracker.global.exception.ErrorCode;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

@Getter
@RequiredArgsConstructor
public enum PostErrorCode implements ErrorCode {

    INVALID_POST(
            HttpStatus.BAD_REQUEST,
            "INVALID_POST",
            "유효하지 않은 게시물 정보입니다."
    ),

    INVALID_POST_JOURNALIST(
            HttpStatus.BAD_REQUEST,
            "INVALID_POST_JOURNALIST",
            "유효하지 않은 기자 정보입니다."
    ),

    NOT_FOUND_CORE_POST(
            HttpStatus.NOT_FOUND,
            "NOT_FOUND_CORE_POST",
            "존재하지 않는 게시물입니다."
    );


    private final HttpStatus status;
    private final String code;
    private final String message;

}
