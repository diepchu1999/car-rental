package com.carrental.search.adapter.in.rest.publicapi;

import com.carrental.search.adapter.in.rest.publicapi.query.SearchVehiclesParameters;
import com.carrental.search.adapter.in.rest.publicapi.response.SearchVehiclesResponse;
import com.carrental.search.application.port.in.SearchVehiclesUseCase;
import com.carrental.shared.api.ApiResponse;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.Parameters;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.media.Schema;
import com.carrental.search.domain.SearchSort;
import com.carrental.shared.rental.DriveMode;
import com.carrental.shared.rental.PickupMethod;
import com.carrental.shared.rental.RentalType;
import org.springframework.http.MediaType;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** API tìm xe công khai theo BR-125/126; không giữ chỗ và không yêu cầu đăng nhập. */
@RestController
@RequestMapping(path = "/api/v1/public/vehicles", produces = MediaType.APPLICATION_JSON_VALUE)
class PublicVehicleSearchController {
    private final SearchVehiclesUseCase search;

    /** Nhận duy nhất cổng tìm kiếm, không biết directory hoặc SQL của module khác. */
    PublicVehicleSearchController(SearchVehiclesUseCase search) {
        this.search = search;
    }

    /** Chuyển tham số HTTP sang query, gọi use case và chỉ trả DTO công khai theo BR-112. */
    @Parameters({
            @Parameter(name = "latitude", in = ParameterIn.QUERY, required = true,
                    schema = @Schema(type = "number", minimum = "-90", maximum = "90")),
            @Parameter(name = "longitude", in = ParameterIn.QUERY, required = true,
                    schema = @Schema(type = "number", minimum = "-180", maximum = "180")),
            @Parameter(name = "startInclusive", in = ParameterIn.QUERY, required = true,
                    schema = @Schema(type = "string", format = "date-time")),
            @Parameter(name = "endExclusive", in = ParameterIn.QUERY, required = true,
                    schema = @Schema(type = "string", format = "date-time")),
            @Parameter(name = "rentalType", in = ParameterIn.QUERY, required = true,
                    schema = @Schema(implementation = RentalType.class)),
            @Parameter(name = "driveMode", in = ParameterIn.QUERY, required = true,
                    schema = @Schema(implementation = DriveMode.class)),
            @Parameter(name = "pickupMethod", in = ParameterIn.QUERY,
                    schema = @Schema(implementation = PickupMethod.class)),
            @Parameter(name = "radiusKm", in = ParameterIn.QUERY,
                    description = "Bán kính tính theo km, mặc định và tối đa lấy từ cấu hình",
                    schema = @Schema(type = "number")),
            @Parameter(name = "seats", in = ParameterIn.QUERY,
                    schema = @Schema(type = "integer", allowableValues = {"4", "5", "7", "16"})),
            @Parameter(name = "transmission", in = ParameterIn.QUERY,
                    schema = @Schema(type = "string", allowableValues = {"MANUAL", "AUTOMATIC"})),
            @Parameter(name = "fuelType", in = ParameterIn.QUERY,
                    schema = @Schema(type = "string", allowableValues = {"PETROL", "DIESEL", "ELECTRIC", "HYBRID"})),
            @Parameter(name = "make", in = ParameterIn.QUERY,
                    schema = @Schema(type = "string")),
            @Parameter(name = "model", in = ParameterIn.QUERY,
                    schema = @Schema(type = "string")),
            @Parameter(name = "collateralFree", in = ParameterIn.QUERY,
                    schema = @Schema(type = "boolean")),
            @Parameter(name = "minRentalAmount", in = ParameterIn.QUERY,
                    schema = @Schema(type = "integer", format = "int64", minimum = "0")),
            @Parameter(name = "maxRentalAmount", in = ParameterIn.QUERY,
                    schema = @Schema(type = "integer", format = "int64", minimum = "0")),
            @Parameter(name = "sort", in = ParameterIn.QUERY,
                    schema = @Schema(implementation = SearchSort.class)),
            @Parameter(name = "limit", in = ParameterIn.QUERY,
                    schema = @Schema(type = "integer", minimum = "1", maximum = "100", defaultValue = "20")),
            @Parameter(name = "cursor", in = ParameterIn.QUERY,
                    description = "Cursor nhận từ nextCursor của trang trước",
                    schema = @Schema(type = "string"))
    })
    @GetMapping
    public ApiResponse<SearchVehiclesResponse> search(
            @Parameter(hidden = true) @RequestParam MultiValueMap<String, String> parameters) {
        return ApiResponse.success(SearchVehiclesResponse.fromDomain(
                search.search(SearchVehiclesParameters.toQuery(parameters))));
    }
}
