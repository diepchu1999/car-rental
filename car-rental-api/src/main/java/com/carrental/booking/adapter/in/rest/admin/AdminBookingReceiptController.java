package com.carrental.booking.adapter.in.rest.admin;

import com.carrental.booking.adapter.in.rest.admin.request.RecordBookingReceiptRequest;
import com.carrental.booking.adapter.in.rest.admin.response.BookingReceiptResponse;
import com.carrental.booking.application.command.RecordBookingReceiptCommand;
import com.carrental.booking.application.port.in.RecordBookingReceiptUseCase;
import com.carrental.shared.api.ApiResponse;
import com.carrental.shared.logging.RequestIdFilter;
import org.slf4j.MDC;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** BR-213/217/239: ghi khoản đã nhận, quyền và tác động nghiệp vụ do use case kiểm. */
@RestController
class AdminBookingReceiptController {
    private final RecordBookingReceiptUseCase receipts;

    AdminBookingReceiptController(RecordBookingReceiptUseCase receipts) {
        this.receipts = receipts;
    }

    @ResponseStatus(HttpStatus.CREATED)
    @PostMapping(path = "/api/v1/admin/bookings/{code}/receipts", consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE)
    public ApiResponse<BookingReceiptResponse> record(@PathVariable("code") String code,
            @RequestHeader("Idempotency-Key") String key, @RequestBody RecordBookingReceiptRequest request) {
        var detail = receipts.record(new RecordBookingReceiptCommand(code, request.amount(), request.bankTransactionReference(),
                request.overrideReason(), key, MDC.get(RequestIdFilter.MDC_KEY)));
        return ApiResponse.success(BookingReceiptResponse.fromDomain(detail));
    }
}
