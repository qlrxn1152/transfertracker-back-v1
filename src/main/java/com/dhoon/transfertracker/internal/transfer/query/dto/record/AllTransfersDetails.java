package com.dhoon.transfertracker.internal.transfer.query.dto.record;

import org.springframework.data.domain.Slice;

import java.util.List;

public record AllTransfersDetails(
        List<TransferDetail> transfers,
        boolean hasNext,
        boolean hasPrevious
) {

    public static AllTransfersDetails create(Slice<TransferDetail> slice) {
        return new AllTransfersDetails(
                slice.getContent(),
                slice.hasNext(),
                slice.hasPrevious()
        );
    }
}
