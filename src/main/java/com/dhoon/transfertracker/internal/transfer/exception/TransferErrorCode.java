package com.dhoon.transfertracker.internal.transfer.exception;

import com.dhoon.transfertracker.global.exception.ErrorCode;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

@Getter
@RequiredArgsConstructor
public enum TransferErrorCode implements ErrorCode {

    TRANSFER_INVALID_PLAYER(
            HttpStatus.BAD_REQUEST,
            "TRANSFER_INVALID_PLAYER",
            "유효하지 않은 선수입니다."
    ),


    TRANSFER_INVALID_TEAM(
            HttpStatus.BAD_REQUEST,
            "TRANSFER_INVALID_TEAM",
            "유효하지 않은 팀입니다."
    ),


    TRANSFER_INVALID_TRANSFER_TYPE(
            HttpStatus.BAD_REQUEST,
            "TRANSFER_INVALID_TRANSFER_TYPE",
            "유효하지 않은 이적 타입입니다."
    ),

    TRANSFER_INVALID_TRANSFER_DATE(
            HttpStatus.BAD_REQUEST,
            "TRANSFER_INVALID_TRANSFER_DATE",
                    "유효하지 않은 이적일입니다."
    ),

    TRANSFER_INVALID_TRANSFER_ID(
            HttpStatus.BAD_REQUEST,
            "TRANSFER_INVALID_TRANSFER_ID",
            "유효하지 않은 이적 아이디입니다."
    ),

    TRANSFER_INVALID_PAGE_VALUE(
            HttpStatus.BAD_REQUEST,
            "TRANSFER_INVALID_PAGE_VALUE",
            "유효하지 않은 페이지 값입니다."
    ),

    TRANSFER_NOT_FOUND(
            HttpStatus.NOT_FOUND,
            "TRANSFER_NOT_FOUND",
            "존재하지 않는 이적입니다."
    );




    private final HttpStatus status;
    private final String code;
    private final String message;

}
