package com.dhoon.transfertracker.internal.transfer.exception;

import com.dhoon.transfertracker.global.exception.BusinessException;

public class InvalidTransferTypeException extends BusinessException {
    public InvalidTransferTypeException() {
        super(TransferErrorCode.TRANSFER_INVALID_TRANSFER_TYPE);
    }
}
