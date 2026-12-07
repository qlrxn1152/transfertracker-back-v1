package com.dhoon.transfertracker.external.openai.exception;

import com.dhoon.transfertracker.global.exception.BusinessException;

public class InvalidClassificationPostResponseException extends BusinessException {
    public InvalidClassificationPostResponseException() {
        super(OpenAiErrorCode.INVALID_CLASSIFICATION_POST_RESPONSE);
    }
}
