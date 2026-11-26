package com.carrental.payment.api;

/** Cờ điều phối nội bộ; receipt luôn là kết quả lần đầu, kể cả khi replay. */
public record ReceiptRecordingRef(ReceiptRef receipt, boolean newlyRecorded) {}
