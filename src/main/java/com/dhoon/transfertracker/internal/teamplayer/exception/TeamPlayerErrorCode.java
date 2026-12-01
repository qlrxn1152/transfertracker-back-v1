package com.dhoon.transfertracker.internal.teamplayer.exception;

import com.dhoon.transfertracker.global.exception.ErrorCode;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.RequestMapping;

@Getter
@RequiredArgsConstructor
public enum TeamPlayerErrorCode implements ErrorCode {

    TEAM_PLAYER_INVALID_PLAYER(
            HttpStatus.BAD_REQUEST,
            "INVALID_PLAYER",
            "유효하지 않은 플레이어입니다."
    ),

    TEAM_PLAYER_INVALID_TEAM(
            HttpStatus.BAD_REQUEST,
            "INVALID_TEAM",
            "유효하지 않은 팀입니다."
    ),

    NATIONAL_TEAM_ASSIGNMENT_NOT_ALLOWED(
            HttpStatus.BAD_REQUEST,
            "TEAM_PLAYER_NATIONAL_TEAM_NOT_ALLOWED",
            "국가대표팀은 선수의 소속 클럽으로 지정할 수 없습니다."
    );


    private final HttpStatus status;
    private final String code;
    private final String message;

}
