package com.dhoon.transfertracker.external.openai.exception;

import com.dhoon.transfertracker.global.exception.BusinessException;

public class InvalidOpenAiResponseException extends BusinessException {
    public InvalidOpenAiResponseException() {
        super(OpenAiErrorCode.INVALID_OPEN_AI_RESPONSE);
    }
}
