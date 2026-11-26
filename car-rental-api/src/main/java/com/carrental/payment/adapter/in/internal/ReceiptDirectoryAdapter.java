package com.carrental.payment.adapter.in.internal;

import com.carrental.payment.api.*;
import com.carrental.payment.application.command.RecordReceiptCommand;
import com.carrental.payment.application.port.in.RecordReceiptUseCase;
import org.springframework.stereotype.Component;

@Component
class ReceiptDirectoryAdapter implements ReceiptDirectory {
    private final RecordReceiptUseCase useCase;
    ReceiptDirectoryAdapter(RecordReceiptUseCase useCase) { this.useCase = useCase; }
    @Override public ReceiptRecordingRef record(ReceiptRecording input) {
        var result = useCase.record(RecordReceiptCommand.from(input.bookingCode(), input.customerAccountCode(), input.branchCode(),
                input.companyBankCode(), input.companyAccountNumber(), input.amount(), input.bankTransactionReference(),
                input.overrideReason(), input.idempotencyKey(), input.requestId()));
        var receipt = result.receipt();
        return new ReceiptRecordingRef(new ReceiptRef(receipt.code(), receipt.bookingCode(), receipt.amount(), receipt.recordedAt()),
                result.newlyRecorded());
    }
}
