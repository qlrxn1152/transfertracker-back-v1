package com.dhoon.transfertracker.internal.post.exception;

import com.dhoon.transfertracker.global.exception.BusinessException;

public class NotFoundPostException extends BusinessException {
    public NotFoundPostException() {
        super(PostErrorCode.NOT_FOUND_POST);
    }
}
