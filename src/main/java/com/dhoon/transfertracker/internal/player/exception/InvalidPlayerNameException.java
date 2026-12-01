package com.dhoon.transfertracker.internal.player.exception;

import com.dhoon.transfertracker.global.exception.BusinessException;
import com.dhoon.transfertracker.global.exception.ErrorCode;

public class InvalidPlayerNameException extends BusinessException {
    public InvalidPlayerNameException() {
        super(PlayerErrorCode.INVALID_PLAYER_NAME);
    }
}
