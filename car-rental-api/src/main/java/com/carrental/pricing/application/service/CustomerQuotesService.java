package com.carrental.pricing.application.service;

import com.carrental.branch.api.BranchDirectory;
import com.carrental.pricing.application.command.CreateQuoteCommand;
import com.carrental.pricing.application.port.in.CreateQuoteUseCase;
import com.carrental.pricing.application.port.in.CustomerQuotesUseCase;
import com.carrental.pricing.application.port.in.GetQuoteUseCase;
import com.carrental.pricing.application.query.GetQuoteQuery;
import com.carrental.pricing.application.view.QuoteDetail;
import com.carrental.pricing.application.view.QuoteDisplay;
import com.carrental.vehicle.api.VehicleDisplayDirectory;
import java.util.Set;
import org.springframework.stereotype.Service;

/** Bổ sung thông tin BR-808 vào kết quả cho khách, tách khỏi snapshot mà booking dùng. */
@Service
class CustomerQuotesService implements CustomerQuotesUseCase {
    private final CreateQuoteUseCase create;
    private final GetQuoteUseCase get;
    private final VehicleDisplayDirectory vehicles;
    private final BranchDirectory branches;

    /** Nhận use case báo giá hiện có và cổng đọc tối thiểu của hai module. */
    CustomerQuotesService(CreateQuoteUseCase create, GetQuoteUseCase get,
            VehicleDisplayDirectory vehicles, BranchDirectory branches) {
        this.create = create;
        this.get = get;
        this.vehicles = vehicles;
        this.branches = branches;
    }

    /** Dùng giá đã lưu của báo giá mới và đọc bổ sung thông tin hiện tại. */
    @Override
    public QuoteDisplay create(CreateQuoteCommand command) {
        return enrich(create.create(command));
    }

    /** Kiểm chủ báo giá trước khi đọc thông tin hiển thị. */
    @Override
    public QuoteDisplay get(GetQuoteQuery query) {
        return enrich(get.get(query));
    }

    /** Báo giá chỉ lưu mã xe, nên tra chi nhánh theo liên kết hiện tại của xe. */
    private QuoteDisplay enrich(QuoteDetail quote) {
        var vehicle = vehicles.findByCodes(Set.of(quote.vehicleCode())).get(quote.vehicleCode());
        var branch = vehicle == null || vehicle.branchId() == null
                ? null : branches.findDisplayById(vehicle.branchId()).orElse(null);
        return new QuoteDisplay(quote, vehicle, branch);
    }
}
