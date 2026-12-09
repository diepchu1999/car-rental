package com.carrental.booking.adapter.in.rest.client;

import com.carrental.booking.application.command.DeclareDepositCommand;
import com.carrental.booking.adapter.in.rest.client.request.CreateBookingRequest;
import com.carrental.booking.adapter.in.rest.client.response.BookingResponse;
import com.carrental.booking.adapter.in.rest.client.response.SearchBookingsResponse;
import com.carrental.booking.adapter.in.rest.client.query.SearchBookingsParameters;
import com.carrental.booking.application.command.CreateBookingCommand;
import com.carrental.booking.application.command.CancelBookingCommand;
import com.carrental.booking.application.query.GetBookingQuery;
import com.carrental.booking.application.port.in.CustomerBookingsUseCase;
import com.carrental.shared.api.ApiResponse;
import java.net.URI;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.Parameters;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.media.Schema;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.*;

/** API khách tạo/đọc/huỷ đơn; quy tắc BR-103/122/131/301/304 nằm trong use case. */
@RestController
@RequestMapping(path = ClientBookingController.BASE_PATH, produces = MediaType.APPLICATION_JSON_VALUE)
class ClientBookingController {
    static final String BASE_PATH = "/api/v1/client/bookings";
    private final CustomerBookingsUseCase bookings;

    /** Nhận kết quả application đã có thông tin hiển thị và chỉ ánh xạ sang HTTP. */
    ClientBookingController(CustomerBookingsUseCase bookings) { this.bookings = bookings; }

    /** Tạo hoặc phát lại kết quả ban đầu, cùng 201 và Location theo api-guideline §5. */
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201",
            description = "Đã tạo", useReturnTypeSchema = true,
            headers = @io.swagger.v3.oas.annotations.headers.Header(name = "Location",
                    description = "Đường dẫn tài nguyên vừa tạo"))
    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ApiResponse<BookingResponse>> create(@RequestBody CreateBookingRequest request,
            @RequestHeader("Idempotency-Key") String key) {
        var display = bookings.create(CreateBookingCommand.from(request.quoteCode(), key));
        return ResponseEntity.created(URI.create(BASE_PATH + "/" + display.booking().code()))
                .body(ApiResponse.success(BookingResponse.fromDisplay(display)));
    }

    /** Chỉ chủ đọc được; GET trả trạng thái hiện tại và không tự chuyển trạng thái theo đồng hồ. */
    @GetMapping("/{code}")
    public ApiResponse<BookingResponse> get(@PathVariable("code") String code) {
        return ApiResponse.success(BookingResponse.fromDisplay(bookings.get(GetBookingQuery.from(code))));
    }

    /** BR-301/304: không nhận body hoặc tiền; use case kiểm chủ và huỷ/nhả chỗ nguyên tử. */
    @PostMapping("/{code}/cancel")
    public ApiResponse<BookingResponse> cancel(@PathVariable("code") String code) {
        return ApiResponse.success(BookingResponse.fromDisplay(bookings.cancel(CancelBookingCommand.from(code))));
    }

    /** BR-214/238: không nhận số tiền; khai báo không phải xác nhận kế toán. */
    @PostMapping("/{code}/deposit-declarations")
    public ApiResponse<BookingResponse> declareDeposit(@PathVariable("code") String code) {
        return ApiResponse.success(BookingResponse.fromDisplay(bookings.declareDeposit(
                DeclareDepositCommand.from(code))));
    }

    /** BR-122: trả trang đơn riêng từ snapshot; chủ và vị trí trang được kiểm trong use case. */
    @Parameters({
            @Parameter(name = "limit", in = ParameterIn.QUERY,
                    schema = @Schema(type = "integer", minimum = "1", maximum = "100", defaultValue = "20")),
            @Parameter(name = "cursor", in = ParameterIn.QUERY,
                    description = "Cursor nhận từ nextCursor của trang trước",
                    schema = @Schema(type = "string"))
    })
    @GetMapping
    public ApiResponse<SearchBookingsResponse> search(
            @Parameter(hidden = true) @RequestParam MultiValueMap<String, String> parameters) {
        return ApiResponse.success(SearchBookingsResponse.fromDisplay(
                bookings.search(SearchBookingsParameters.toQuery(parameters))));
    }
}
