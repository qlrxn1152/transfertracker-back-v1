package com.dhoon.transfertracker.external.openai.exception;

import com.dhoon.transfertracker.global.exception.BusinessException;

public class InvalidGenerationPostRequestException extends BusinessException {
    public InvalidGenerationPostRequestException() {
        super(OpenAiErrorCode.INVALID_GENERATION_POST_REQUEST);
    }
}
