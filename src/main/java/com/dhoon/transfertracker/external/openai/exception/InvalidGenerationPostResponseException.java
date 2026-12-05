package com.dhoon.transfertracker.external.openai.exception;

import com.dhoon.transfertracker.global.exception.BusinessException;

public class InvalidGenerationPostResponseException extends BusinessException {
    public InvalidGenerationPostResponseException() {
        super(OpenAiErrorCode.INVALID_GENERATION_POST_RESPONSE);
    }
}
