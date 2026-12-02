package com.dhoon.transfertracker.internal.transfer.exception;

import com.dhoon.transfertracker.global.exception.BusinessException;

public class InvalidTransferSearchPageValueException extends BusinessException {
    public InvalidTransferSearchPageValueException() {
        super(TransferErrorCode.TRANSFER_INVALID_PAGE_VALUE);
    }
}
