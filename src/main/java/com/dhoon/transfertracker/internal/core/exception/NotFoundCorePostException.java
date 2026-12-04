package com.dhoon.transfertracker.internal.core.exception;

import com.dhoon.transfertracker.global.exception.BusinessException;

public class NotFoundCorePostException extends BusinessException {
    public NotFoundCorePostException() {
        super(
                PostErrorCode.NOT_FOUND_CORE_POST
        );

    }
}
