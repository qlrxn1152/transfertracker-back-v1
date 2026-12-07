package com.dhoon.transfertracker.external.openai.exception;

import com.dhoon.transfertracker.global.exception.BusinessException;

public class InvalidClassificationPostRequestException extends BusinessException {
    public InvalidClassificationPostRequestException() {
        super(OpenAiErrorCode.INVALID_CLASSIFICATION_POST_REQUEST);
    }
}
