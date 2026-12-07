package com.dhoon.transfertracker.external.openai.exception;

import com.dhoon.transfertracker.global.exception.ErrorCode;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

@RequiredArgsConstructor
@Getter
public enum OpenAiErrorCode implements ErrorCode {

    INVALID_OPEN_AI_RESPONSE(
            HttpStatus.BAD_GATEWAY,
            "INVALID_OPEN_AI_RESPONSE",
            "OPEN AI API의 응답 데이터가 올바르지 않습니다."
    ),

    INVALID_GENERATION_POST_REQUEST(
            HttpStatus.BAD_GATEWAY,
            "INVALID_GENERATION_POST_REQUEST",
            "OPEN AI API의 포스트 생성 요청 데이터가 올바르지 않습니다."
    ),

    INVALID_GENERATION_POST_RESPONSE(
            HttpStatus.BAD_GATEWAY,
            "INVALID_GENERATION_POST_RESPONSE",
            "OPEN AI 생성된 게시물의 응답 데이터가 올바르지 않습니다."
    ),

    INVALID_CLASSIFICATION_POST_REQUEST(
            HttpStatus.BAD_GATEWAY,
            "INVALID_CLASSIFICATION_POST_REQUEST",
            "OPEN AI API의 포스트 분류 요청 데이터가 올바르지 않습니다."
    ),

    INVALID_CLASSIFICATION_POST_RESPONSE(
            HttpStatus.BAD_GATEWAY,
            "INVALID_CLASSIFICATION_POST_RESPONSE",
            "OPEN AI API의 포스트 분류 응답 데이터가 올바르지 않습니다."
    );

    private final HttpStatus status;
    private final String code;
    private final String message;

}
