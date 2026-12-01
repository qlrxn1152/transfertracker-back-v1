package com.dhoon.transfertracker.internal.player.exception;

import com.dhoon.transfertracker.global.exception.BusinessException;

public class InvalidPlayerApiIdException extends BusinessException {
    public InvalidPlayerApiIdException() {
        super(PlayerErrorCode.INVALID_PLAYER_API_ID);

    }
}
