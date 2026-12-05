package com.dhoon.transfertracker.internal.core.exception;

import com.dhoon.transfertracker.global.exception.BusinessException;

public class InvalidJournalistException extends BusinessException {
    public InvalidJournalistException() {
        super(PostErrorCode.INVALID_POST_JOURNALIST);
    }
}
