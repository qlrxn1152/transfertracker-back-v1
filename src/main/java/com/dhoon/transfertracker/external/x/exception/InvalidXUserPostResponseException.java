package com.dhoon.transfertracker.external.x.exception;

import com.dhoon.transfertracker.global.exception.BusinessException;

public class InvalidXUserPostResponseException extends BusinessException {
    public InvalidXUserPostResponseException() {
        super(XErrorCode.INVALID_X_RESPONSE);
    }
}
