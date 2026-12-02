package com.dhoon.transfertracker.internal.transfer.exception;

import com.dhoon.transfertracker.global.exception.BusinessException;

public class NotFoundTransferException extends BusinessException {
    public NotFoundTransferException() {
        super(TransferErrorCode.TRANSFER_NOT_FOUND);
    }
}
