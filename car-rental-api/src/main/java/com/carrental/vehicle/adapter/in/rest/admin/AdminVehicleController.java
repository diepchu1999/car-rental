package com.carrental.vehicle.adapter.in.rest.admin;

import com.carrental.shared.api.ApiResponse;
import com.carrental.vehicle.adapter.in.rest.admin.request.CreateVehicleRequest;
import com.carrental.vehicle.adapter.in.rest.admin.request.ChangeVehicleDailyRateRequest;
import com.carrental.vehicle.application.command.ChangeVehicleDailyRateCommand;
import com.carrental.vehicle.application.port.in.ChangeVehicleDailyRateUseCase;
import com.carrental.vehicle.adapter.in.rest.admin.response.VehicleResponse;
import com.carrental.vehicle.application.command.ApproveVehicleCommand;
import com.carrental.vehicle.application.command.CreateVehicleCommand;
import com.carrental.vehicle.application.command.SubmitVehicleForApprovalCommand;
import com.carrental.vehicle.application.port.in.ApproveVehicleUseCase;
import com.carrental.vehicle.application.port.in.CreateVehicleUseCase;
import com.carrental.vehicle.application.port.in.GetVehicleUseCase;
import com.carrental.vehicle.application.port.in.SubmitVehicleForApprovalUseCase;
import com.carrental.vehicle.application.query.GetVehicleQuery;
import com.carrental.vehicle.domain.OwnershipType;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;

/**
 * Cung cấp API tạo, đọc, gửi duyệt, duyệt và đổi giá xe theo BR-003, BR-005, BR-010, BR-234.
 *
 * <p>Chỉ chuyển đổi dữ liệu HTTP và gọi port đầu vào, không truy cập JDBC.
 * API GĐ1 cố định COMPANY, không rẽ nhánh theo loại sở hữu.
 * Namespace admin yêu cầu xác thực; mọi use case kiểm vai và phạm vi theo BR-810.
 * Quyền nhập giá lúc tạo được kiểm riêng ở use case tạo.
 * Không suy quyền dữ liệu từ việc đã qua namespace admin.
 */
@RestController
@RequestMapping(path = AdminVehicleController.BASE_PATH, produces = MediaType.APPLICATION_JSON_VALUE)
class AdminVehicleController {

    static final String BASE_PATH = "/api/v1/admin/vehicles";

    private final CreateVehicleUseCase createVehicleUseCase;
    private final GetVehicleUseCase getVehicleUseCase;
    private final SubmitVehicleForApprovalUseCase submitVehicleUseCase;
    private final ApproveVehicleUseCase approveVehicleUseCase;
    private final ChangeVehicleDailyRateUseCase changeVehicleDailyRateUseCase;

    /**
     * Nhận các chức năng ứng dụng qua interface.
     *
     * @param createVehicleUseCase tạo xe bản nháp
     * @param getVehicleUseCase đọc xe theo mã
     * @param submitVehicleUseCase gửi duyệt
     * @param approveVehicleUseCase phê duyệt
     * @param changeVehicleDailyRateUseCase đổi giá ngày, không đổi trạng thái
     */
    AdminVehicleController(CreateVehicleUseCase createVehicleUseCase,
                           GetVehicleUseCase getVehicleUseCase,
                           SubmitVehicleForApprovalUseCase submitVehicleUseCase,
                           ApproveVehicleUseCase approveVehicleUseCase,
                           ChangeVehicleDailyRateUseCase changeVehicleDailyRateUseCase) {
        this.createVehicleUseCase = createVehicleUseCase;
        this.getVehicleUseCase = getVehicleUseCase;
        this.submitVehicleUseCase = submitVehicleUseCase;
        this.approveVehicleUseCase = approveVehicleUseCase;
        this.changeVehicleDailyRateUseCase = changeVehicleDailyRateUseCase;
    }

    /**
     * Tạo xe COMPANY ở DRAFT và trả Location theo mã nghiệp vụ.
     *
     * @param request dữ liệu JSON chưa kiểm tra
     * @return HTTP 201 cùng response xe vừa tạo
     */
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201",
            description = "Đã tạo", useReturnTypeSchema = true,
            headers = @io.swagger.v3.oas.annotations.headers.Header(name = "Location",
                    description = "Đường dẫn tài nguyên vừa tạo"))
    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ApiResponse<VehicleResponse>> create(@RequestBody CreateVehicleRequest request) {
        CreateVehicleCommand command = CreateVehicleCommand.from(
                request.plateNumber(), OwnershipType.COMPANY, request.fuelType(),
                request.branchCode(), request.inspectionExpiresOn(), request.liabilityInsuranceExpiresOn(),
                request.seats(), request.transmission(), request.make(), request.model(), request.dailyRate()
        );
        VehicleResponse response = VehicleResponse.fromDomain(createVehicleUseCase.create(command));
        return ResponseEntity.created(URI.create(BASE_PATH + "/" + response.code()))
                .body(ApiResponse.success(response));
    }

    /**
     * Đọc xe theo mã, không áp lại điều kiện giấy tờ của bước duyệt.
     * Use case kiểm ADMIN hoặc STAFF/MANAGER thuộc chi nhánh có xe theo BR-810.
     *
     * @param code mã nghiệp vụ trên URL
     * @return HTTP 200 cùng dữ liệu xe
     */
    @GetMapping("/{code}")
    public ApiResponse<VehicleResponse> get(@PathVariable("code") String code) {
        return ApiResponse.success(VehicleResponse.fromDomain(
                getVehicleUseCase.get(GetVehicleQuery.from(code))
        ));
    }

    /**
     * Đổi duy nhất giá ngày theo BR-234, trả cùng hợp đồng chi tiết như GET.
     * Use case kiểm ADMIN hoặc MANAGER của chi nhánh có xe theo BR-810.
     *
     * @param code mã nghiệp vụ của xe trên URL
     * @param request giá ngày thô cần kiểm tra tại command
     * @return dữ liệu xe sau cập nhật, không đổi hình dạng response
     */
    @PutMapping(path = "/{code}/daily-rate", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ApiResponse<VehicleResponse> changeDailyRate(@PathVariable("code") String code,
            @RequestBody ChangeVehicleDailyRateRequest request) {
        return ApiResponse.success(VehicleResponse.fromDomain(changeVehicleDailyRateUseCase.changeDailyRate(
                ChangeVehicleDailyRateCommand.from(code, request.dailyRate()))));
    }

    /**
     * Gửi xe vào trạng thái chờ duyệt, không nhận trạng thái đích từ client.
     *
     * @param code mã xe
     * @return HTTP 200 cùng hồ sơ sau khi gửi duyệt
     */
    @PostMapping("/{code}/submit-for-approval")
    public ApiResponse<VehicleResponse> submitForApproval(@PathVariable("code") String code) {
        return ApiResponse.success(VehicleResponse.fromDomain(
                submitVehicleUseCase.submitForApproval(SubmitVehicleForApprovalCommand.from(code))
        ));
    }

    /**
     * Duyệt xe theo ngày server, không nhận ngày duyệt hoặc trạng thái từ client.
     *
     * @param code mã xe
     * @return HTTP 200 cùng hồ sơ sau khi duyệt
     */
    @PostMapping("/{code}/approve")
    public ApiResponse<VehicleResponse> approve(@PathVariable("code") String code) {
        return ApiResponse.success(VehicleResponse.fromDomain(
                approveVehicleUseCase.approve(ApproveVehicleCommand.from(code))
        ));
    }
}
