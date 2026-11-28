package com.carrental.booking.application.view;

import java.math.BigDecimal;
import java.time.Instant;

/** Kết quả bất biến của lần ghi, dùng lại nguyên vẹn khi replay. */
public record BookingReceiptDetail(String code, String bookingCode, BigDecimal amount, Instant recordedAt) { }
