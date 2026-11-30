package com.carrental.booking.application.port.in;

import com.carrental.booking.application.command.RecordBookingReceiptCommand;
import com.carrental.booking.application.view.BookingReceiptDetail;

public interface RecordBookingReceiptUseCase {
    BookingReceiptDetail record(RecordBookingReceiptCommand command);
}
