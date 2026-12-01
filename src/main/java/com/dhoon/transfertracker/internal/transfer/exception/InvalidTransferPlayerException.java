package com.dhoon.transfertracker.internal.transfer.exception;

import com.dhoon.transfertracker.global.exception.BusinessException;

public class InvalidTransferPlayerException extends BusinessException {
    public InvalidTransferPlayerException() {
        super(TransferErrorCode.TRANSFER_INVALID_PLAYER);
    }
}
