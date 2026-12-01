package com.dhoon.transfertracker.internal.player.exception;

import com.dhoon.transfertracker.global.exception.BusinessException;

public class InvalidPlayerIdException extends BusinessException {
    public InvalidPlayerIdException() {
        super(PlayerErrorCode.INVALID_PLAYER_ID);
    }
}
