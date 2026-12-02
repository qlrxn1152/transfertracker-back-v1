package com.dhoon.transfertracker.internal.transfer.exception;

import com.dhoon.transfertracker.global.exception.BusinessException;

public class InvalidTransferIdException extends BusinessException {
    public InvalidTransferIdException() {
        super(TransferErrorCode.TRANSFER_INVALID_TRANSFER_ID);
    }
}
