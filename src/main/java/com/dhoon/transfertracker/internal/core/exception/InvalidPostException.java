package com.dhoon.transfertracker.internal.core.exception;

import com.dhoon.transfertracker.global.exception.BusinessException;

public class InvalidPostException extends BusinessException {
    public InvalidPostException(String message) {
        super(PostErrorCode.INVALID_POST, message);
    }
}
