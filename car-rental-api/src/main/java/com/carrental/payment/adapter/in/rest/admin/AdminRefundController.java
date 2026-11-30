package com.carrental.payment.adapter.in.rest.admin;

import com.carrental.payment.adapter.in.rest.admin.request.CompleteRefundRequest;
import com.carrental.payment.adapter.in.rest.admin.response.RefundCompletionResponse;
import com.carrental.payment.adapter.in.rest.admin.response.RefundDestinationResponse;
import com.carrental.payment.application.command.CompleteRefundCommand;
import com.carrental.payment.application.command.PrepareRefundDestinationCommand;
import com.carrental.payment.application.port.in.CompleteRefundUseCase;
import com.carrental.payment.application.port.in.PrepareRefundDestinationUseCase;
import com.carrental.shared.api.ApiResponse;
import com.carrental.shared.logging.RequestIdFilter;
import org.slf4j.MDC;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Biên admin cho việc chuẩn bị đích chuyển rồi đánh dấu đã hoàn (BR-213/215). */
@RestController
@RequestMapping(path = "/api/v1/admin/refunds/{code}", produces = MediaType.APPLICATION_JSON_VALUE)
class AdminRefundController {
    private final PrepareRefundDestinationUseCase destinations;
    private final CompleteRefundUseCase completions;

    /** Chỉ nhận cổng vào cho hai thao tác hoàn tiền. */
    AdminRefundController(PrepareRefundDestinationUseCase destinations, CompleteRefundUseCase completions) {
        this.destinations = destinations;
        this.completions = completions;
    }

    /** Trả dữ liệu chuyển khoản và tham chiếu bản sao thuộc đúng khoản phải hoàn đã kiểm quyền. */
    @ResponseStatus(HttpStatus.CREATED)
    @PostMapping("/destination-snapshots")
    public ApiResponse<RefundDestinationResponse> prepare(@PathVariable("code") String code) {
        return ApiResponse.success(RefundDestinationResponse.fromDomain(destinations.prepare(
                new PrepareRefundDestinationCommand(code, MDC.get(RequestIdFilter.MDC_KEY)))));
    }

    /** Ghi nhận khoản đã chuyển, dùng khoá phát lại và mã truy vết từ biên HTTP. */
    @ResponseStatus(HttpStatus.CREATED)
    @PostMapping(path = "/completions", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ApiResponse<RefundCompletionResponse> complete(@PathVariable("code") String code,
            @RequestHeader("Idempotency-Key") String key, @RequestBody CompleteRefundRequest request) {
        return ApiResponse.success(RefundCompletionResponse.fromDomain(completions.complete(
                CompleteRefundCommand.from(code, request.destinationReference(), key, MDC.get(RequestIdFilter.MDC_KEY)))));
    }
}
