package com.carrental.payment.application.port.in;

import com.carrental.payment.application.command.RecordReceiptCommand;
import com.carrental.payment.application.view.ReceiptRecordingResult;

public interface RecordReceiptUseCase {
    /** BR-213/239: bắt buộc transaction ngoài để booking điều phối khoản thu, trạng thái và khoá lịch. */
    ReceiptRecordingResult record(RecordReceiptCommand command);
}
