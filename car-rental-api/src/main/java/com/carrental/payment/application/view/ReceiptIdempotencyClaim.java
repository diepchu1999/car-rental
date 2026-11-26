package com.carrental.payment.application.view;

import com.carrental.payment.domain.ReceiptIdempotency;

public record ReceiptIdempotencyClaim(ReceiptIdempotency record, boolean newlyClaimed) {}
