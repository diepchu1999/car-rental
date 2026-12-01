package com.carrental.branch.adapter.out.persistence;

import com.carrental.branch.application.port.out.ReadBranchPort;
import com.carrental.branch.application.view.BranchDetail;
import com.carrental.branch.application.view.BranchDisplayDetail;
import com.carrental.branch.application.view.BranchDistanceSummary;
import com.carrental.branch.application.query.ListNearbyBranchesQuery;
import com.carrental.shared.sql.SqlLoader;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.support.DataAccessUtils;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Hiện thực cổng đọc chi nhánh bằng Native SQL và JDBC.
 *
 * <p>Adapter chỉ truy xuất và ánh xạ dữ liệu.
 * Việc chuyển kết quả không tìm thấy thành lỗi nghiệp vụ thuộc service.
 *
 * <p>Ranh giới transaction do application service quản lý.
 */
@Repository
class BranchReadAdapter implements ReadBranchPort {

    private final NamedParameterJdbcTemplate jdbcTemplate;
    private final String findByCodeSql;
    private final String findDisplayByCodesSql;
    private final String findByIdSql;
    private final String findWithinRadiusSql;

    /**
     * Khởi tạo adapter và tải câu truy vấn một lần.
     *
     * <p>Nội dung SQL được giữ lại để sử dụng cho các lần gọi,
     * không đọc lại tài nguyên ở mỗi yêu cầu.
     *
     * @param jdbcTemplate công cụ thực thi SQL với tham số có tên
     * @param sqlLoader bộ đọc tài nguyên SQL từ classpath
     * @throws IllegalStateException nếu không đọc được tài nguyên SQL
     *                               hoặc nội dung SQL chỉ chứa khoảng trắng
     */
    BranchReadAdapter(
            NamedParameterJdbcTemplate jdbcTemplate,
            SqlLoader sqlLoader
    ) {
        this.jdbcTemplate = jdbcTemplate;
        this.findDisplayByCodesSql = sqlLoader.load(BranchSqlPaths.FIND_DISPLAY_BY_CODES);
        this.findByIdSql = sqlLoader.load(BranchSqlPaths.FIND_BY_ID);
        this.findWithinRadiusSql = sqlLoader.load(BranchSqlPaths.FIND_WITHIN_RADIUS);
        this.findByCodeSql = sqlLoader.load(
                BranchSqlPaths.FIND_BY_CODE
        );
    }

    /** Đọc một lô qua tham số có tên, trong schema do module sở hữu. */
    @Override
    public List<BranchDisplayDetail> findDisplayByCodes(Set<String> codes) {
        return jdbcTemplate.query(findDisplayByCodesSql, new MapSqlParameterSource("codes", codes),
                (row, index) -> new BranchDisplayDetail(row.getString("code"), row.getString("name"), row.getString("address")));
    }

    /**
     * Tra cứu chi nhánh theo mã nghiệp vụ và ánh xạ kết quả sang view.
     *
     * <p>Mã được truyền bằng tham số truy vấn, không nối vào chuỗi SQL.
     * Giá trị mã được giữ nguyên, không cắt khoảng trắng hoặc đổi kiểu chữ.
     *
     * <p>Không tìm thấy trả Optional rỗng. Lỗi truy vấn vẫn được báo lỗi,
     * không chuyển thành kết quả không tìm thấy.
     *
     * @param code mã nghiệp vụ cần tìm, không được null hoặc trắng
     * @return chi tiết chi nhánh nếu tìm thấy; Optional rỗng nếu không có
     * @throws DataAccessException nếu truy vấn hoặc ánh xạ dữ liệu thất bại,
     *                             hoặc kết quả có nhiều hơn một dòng
     */
    @Override
    public Optional<BranchDetail> findByCode(String code) {
        MapSqlParameterSource parameters =
                new MapSqlParameterSource("code", code);

        List<BranchDetail> branches = jdbcTemplate.query(
                findByCodeSql,
                parameters,
                BranchRowMappers.DETAIL
        );

        return DataAccessUtils.optionalResult(branches);
    }

    /** Đọc bằng khóa chính có tham số, chỉ truy cập schema branch theo ADR-0008. */
    @Override
    public Optional<BranchDetail> findById(long id) {
        return DataAccessUtils.optionalResult(jdbcTemplate.query(findByIdSql,
                new MapSqlParameterSource("id", id), BranchRowMappers.DETAIL));
    }

    /** Thực thi một SELECT có tham số; không tính khoảng cách hoặc lọc bán kính trong Java. */
    @Override
    public List<BranchDistanceSummary> findWithinRadius(ListNearbyBranchesQuery query) {
        MapSqlParameterSource parameters = new MapSqlParameterSource()
                .addValue("latitude", query.origin().latitude())
                .addValue("longitude", query.origin().longitude())
                .addValue("radius_meters", query.radiusMeters());
        return jdbcTemplate.query(findWithinRadiusSql, parameters, BranchRowMappers.DISTANCE);
    }
}
