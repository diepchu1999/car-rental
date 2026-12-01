package com.carrental.payment.adapter.in.rest.admin;

import com.carrental.payment.adapter.in.rest.admin.response.PendingRefundResponse;
import com.carrental.payment.application.port.in.SearchPendingRefundsUseCase;
import com.carrental.shared.api.ApiResponse;
import com.carrental.shared.api.CursorPageParameters;
import com.carrental.shared.api.CursorPageResponse;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.Parameters;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.media.Schema;
import org.springframework.http.MediaType;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Biên HTTP admin đọc hàng chờ khoản phải hoàn. Quyền tra cứu do use case kiểm. */
@RestController
class AdminPendingRefundsController {
    private final SearchPendingRefundsUseCase refunds;

    /** Dùng cổng vào của payment để giữ quy tắc lọc và phân trang ở tầng application. */
    AdminPendingRefundsController(SearchPendingRefundsUseCase refunds) {
        this.refunds = refunds;
    }

    /**
     * @param parameters mỗi tham số limit và cursor xuất hiện tối đa một lần
     * @return trang khoản chưa hoàn kèm hạn đã lưu và mã nghiệp vụ
     */
    @Parameters({
            @Parameter(name = "limit", in = ParameterIn.QUERY,
                    schema = @Schema(type = "integer", minimum = "1", maximum = "100", defaultValue = "20")),
            @Parameter(name = "cursor", in = ParameterIn.QUERY,
                    description = "Cursor nhận từ nextCursor của trang trước",
                    schema = @Schema(type = "string"))
    })
    @GetMapping(path = "/api/v1/admin/refunds/pending", produces = MediaType.APPLICATION_JSON_VALUE)
    public ApiResponse<CursorPageResponse<PendingRefundResponse>> search(
            @Parameter(hidden = true) @RequestParam MultiValueMap<String, String> parameters) {
        var page = refunds.search(CursorPageParameters.toQuery(parameters));
        return ApiResponse.success(CursorPageResponse.fromDomain(page, PendingRefundResponse::fromDomain));
    }
}
