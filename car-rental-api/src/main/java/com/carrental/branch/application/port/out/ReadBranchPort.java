package com.carrental.branch.application.port.out;

import com.carrental.branch.application.view.BranchDetail;
import com.carrental.branch.application.view.BranchDisplayDetail;
import com.carrental.branch.application.view.BranchDistanceSummary;
import com.carrental.branch.application.query.ListNearbyBranchesQuery;

import java.util.Optional;
import java.util.Set;
import java.util.List;

/**
 * Cổng đầu ra cho việc đọc dữ liệu chi nhánh.
 *
 * <p>Application phụ thuộc hợp đồng này thay vì JDBC
 * hoặc cách tổ chức câu truy vấn.
 */
public interface ReadBranchPort {

    /** Đọc thông tin hiển thị hiện tại BR-808 theo tập mã không rỗng. */
    List<BranchDisplayDetail> findDisplayByCodes(Set<String> codes);

    /**
     * Tìm chi tiết chi nhánh theo mã nghiệp vụ.
     *
     * <p>Kết quả rỗng chỉ biểu thị không tìm thấy chi nhánh.
     * Lỗi truy cập dữ liệu phải được báo lỗi, không chuyển thành kết quả rỗng.
     *
     * <p>Service quyết định cách xử lý trường hợp không tìm thấy.
     *
     * @param code mã nghiệp vụ cần tìm, không được null hoặc trắng
     * @return chi tiết chi nhánh nếu tìm thấy; Optional rỗng nếu không có;
     *         không bao giờ trả null
     */
    Optional<BranchDetail> findByCode(String code);

    /** Đọc chi nhánh theo ID dương nội bộ; không tìm thấy trả rỗng, không nuốt lỗi lưu trữ. */
    Optional<BranchDetail> findById(long id);

    /** Truy vấn địa lý một lần, trả các chi nhánh và khoảng cách mét; không truy vấn chéo schema. */
    List<BranchDistanceSummary> findWithinRadius(ListNearbyBranchesQuery query);
}
