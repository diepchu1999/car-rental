package com.carrental.payment.application.view;

import com.carrental.payment.domain.RefundDueReason;
import java.math.BigDecimal;
import java.time.Instant;

/**
 * Dòng đọc của khoản chưa hoàn theo BR-215.
 *
 * @param code mã khoản phải hoàn
 * @param bookingCode mã đơn phát sinh khoản hoàn
 * @param branchCode mã chi nhánh của đơn
 * @param amount số tiền VND từ sổ
 * @param reason nguồn phát sinh nghĩa vụ hoàn
 * @param createdAt mốc phát sinh đã lưu
 * @param dueAt hạn hoàn đã đóng băng
 * @param calendarIncomplete hạn được tính khi lịch lễ khai báo chưa đủ
 */
public record PendingRefundListItem(String code, String bookingCode, String branchCode, BigDecimal amount,
        RefundDueReason reason, Instant createdAt, Instant dueAt, boolean calendarIncomplete) { }
