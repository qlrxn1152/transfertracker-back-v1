package com.dhoon.transfertracker.internal.transfer.exception;

import com.dhoon.transfertracker.global.exception.BusinessException;

public class InvalidTransferTeamException extends BusinessException {
    public InvalidTransferTeamException() {
        super(TransferErrorCode.TRANSFER_INVALID_TEAM);
    }
}
