package com.carrental.branch.adapter.in.internal;

import com.carrental.branch.api.BranchDirectory;
import com.carrental.branch.api.BranchDisplayRef;
import com.carrental.branch.application.port.in.FindBranchDisplayUseCase;
import com.carrental.branch.api.BranchRef;
import com.carrental.branch.api.BranchSearchView;
import com.carrental.branch.application.port.in.FindBranchUseCase;
import com.carrental.branch.application.port.in.FindBranchByIdUseCase;
import com.carrental.branch.application.query.FindBranchByIdQuery;
import com.carrental.branch.application.port.in.ListNearbyBranchesUseCase;
import com.carrental.branch.application.query.GetBranchQuery;
import com.carrental.branch.application.query.ListNearbyBranchesQuery;
import org.springframework.stereotype.Component;
import java.util.List;
import java.util.Optional;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/** Nối cổng cross-module với use case và đổi view nội bộ sang API theo ADR-0004/0008. */
@Component
class BranchDirectoryAdapter implements BranchDirectory {
    private final FindBranchUseCase lookup;
    private final ListNearbyBranchesUseCase nearby;
    private final FindBranchByIdUseCase lookupById;
    private final FindBranchDisplayUseCase display;

    /** Nhận các use case được Spring bọc transaction; không truy cập persistence trực tiếp. */
    BranchDirectoryAdapter(FindBranchUseCase lookup, ListNearbyBranchesUseCase nearby,
            FindBranchByIdUseCase lookupById, FindBranchDisplayUseCase display) {
        this.lookup = lookup;
        this.nearby = nearby;
        this.lookupById = lookupById;
        this.display = display;
    }

    /** Chuyển tham chiếu ID sang mã qua use case của branch, không đọc chéo schema (ADR-0008). */
    @Override
    public Optional<BranchRef> findById(long id) {
        return lookupById.findById(new FindBranchByIdQuery(id))
                .map(detail -> new BranchRef(detail.id(), detail.code()));
    }

    /** Giữ nguyên mã đầu vào, kết quả rỗng và lỗi của hợp đồng tra chi nhánh cũ (BR-003). */
    @Override
    public Optional<BranchRef> findByCode(String code) {
        return lookup.find(GetBranchQuery.from(code))
                .map(detail -> new BranchRef(detail.id(), detail.code()));
    }

    /** Chỉ đưa tên và địa chỉ hiện tại qua biên module (BR-808). */
    @Override
    public Optional<BranchDisplayRef> findDisplayById(long id) {
        return lookupById.findById(new FindBranchByIdQuery(id))
                .map(detail -> new BranchDisplayRef(detail.code(), detail.name(), detail.address()));
    }

    /** Bảo toàn một lượt đọc theo lô và để bên gọi ghép theo mã. */
    @Override
    public Map<String, BranchDisplayRef> findDisplayByCodes(Set<String> codes) {
        return display.findDisplayByCodes(codes).stream().collect(Collectors.toUnmodifiableMap(
                detail -> detail.code(), detail -> new BranchDisplayRef(detail.code(), detail.name(), detail.address())));
    }

    /** Chỉ ánh xạ dữ liệu; không đổi mét sang km, không tính lại khoảng cách. */
    @Override
    public List<BranchSearchView> findWithinRadius(Double latitude, Double longitude, Double radiusMeters) {
        return nearby.list(ListNearbyBranchesQuery.from(latitude, longitude, radiusMeters)).stream()
                .map(view -> new BranchSearchView(view.id(), view.code(), view.name(),
                        view.address(), view.latitude(), view.longitude(), view.distanceMeters()))
                .toList();
    }
}
