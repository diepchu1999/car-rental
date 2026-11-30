package com.carrental.payment.application.view;

/** newlyRecorded chỉ dùng điều phối nội bộ: không áp trạng thái/hoàn tiền lần nữa khi phát lại. */
public record ReceiptRecordingResult(ReceiptDetail receipt, boolean newlyRecorded) {}
