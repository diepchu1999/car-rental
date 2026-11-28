package com.carrental.payment.application.port.in;

import com.carrental.payment.application.command.AllocateReceiptCommand;
import com.carrental.payment.application.view.ReceiptAllocationDetail;

public interface AllocateReceiptUseCase {
    /** Gọi ngay sau receipt mới trong cùng transaction; không phân bổ lại receipt cũ khi replay key. */
    ReceiptAllocationDetail allocate(AllocateReceiptCommand command);
}
