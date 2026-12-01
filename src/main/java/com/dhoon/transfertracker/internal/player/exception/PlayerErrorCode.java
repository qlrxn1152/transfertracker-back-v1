package com.dhoon.transfertracker.internal.player.exception;

import com.dhoon.transfertracker.global.exception.ErrorCode;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

@Getter
@RequiredArgsConstructor
public enum PlayerErrorCode implements ErrorCode {

    INVALID_PLAYER_NAME(
            HttpStatus.BAD_REQUEST,
            "INVALID_PLAYER_NAME",
            "유효하지 않은 플레이어 이름입니다."
    ),

    INVALID_PLAYER_API_ID(
            HttpStatus.BAD_REQUEST,
            "INVALID_PLAYER_API_ID",
                    "유효하지 않은 외부 플레이어 아이디입니다."
    ),

    INVALID_PLAYER_ID(
            HttpStatus.BAD_REQUEST,
            "INVALID_PLAYER_ID",
            "유효하지 않은 플레이어 아이디입니다."
    ),

    PLAYER_NOT_FOUND(
            HttpStatus.NOT_FOUND,
            "PLAYER_NOT_FOUND",
            "존재하지 않는 선수입니다."
    );


    private final HttpStatus status;
    private final String code;
    private final String message;

}
