package com.dhoon.transfertracker.internal.transfer.exception;

import com.dhoon.transfertracker.global.exception.BusinessException;

public class InvalidTransferDateException extends BusinessException {
    public InvalidTransferDateException() {
        super(TransferErrorCode.TRANSFER_INVALID_TRANSFER_DATE);
    }
}
