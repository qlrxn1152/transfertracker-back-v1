package com.dhoon.transfertracker.global.exception;

public class InvalidPageException extends BusinessException {

    public InvalidPageException() {
        super(CommonErrorCode.INVALID_PAGE);
    }

}
