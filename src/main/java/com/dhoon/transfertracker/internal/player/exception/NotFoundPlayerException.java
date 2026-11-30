package com.dhoon.transfertracker.internal.player.exception;

import com.dhoon.transfertracker.global.exception.BusinessException;

public class NotFoundPlayerException extends BusinessException {
    public NotFoundPlayerException() {
        super(PlayerErrorCode.PLAYER_NOT_FOUND);
    }
}
