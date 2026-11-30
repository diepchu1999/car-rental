package com.carrental.booking.application.port.in;

import com.carrental.booking.application.command.DeclareDepositCommand;
import com.carrental.booking.application.view.BookingDetail;

/** BR-214/238: báo đã chuyển cọc, chưa xác nhận đã nhận tiền. */
public interface DeclareDepositUseCase { BookingDetail declare(DeclareDepositCommand command); }
