package com.dhoon.transfertracker.internal.post.exception;

import com.dhoon.transfertracker.global.exception.BusinessException;

public class InvalidPostIdException extends BusinessException {
    public InvalidPostIdException() {
        super(PostErrorCode.INVALID_POST_ID);
    }
}
