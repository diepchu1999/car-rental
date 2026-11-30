package com.carrental.payment.api;

import java.math.BigDecimal;
import java.time.Instant;

public record ReceiptRef(String code, String bookingCode, BigDecimal amount, Instant recordedAt) {}
