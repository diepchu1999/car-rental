package com.carrental.branch.adapter.out.persistence;

/**
 * Tập trung đường dẫn các tài nguyên SQL của persistence adapter chi nhánh.
 *
 * <p>Đường dẫn tính từ gốc classpath, không phải đường dẫn
 * tuyệt đối trên máy và không chứa tiền tố src/main/resources.
 */
final class BranchSqlPaths {

    /** Đọc các trường hiển thị BR-808 trong cùng một lô. */
    static final String FIND_DISPLAY_BY_CODES = "sql/branch/find_branch_display_by_codes.sql";

    /** Tra chi nhánh từ ID nội bộ để trả mã nghiệp vụ qua API module. */
    static final String FIND_BY_ID = "sql/branch/find_branch_by_id.sql";

    /** Truy vấn production tìm chi nhánh trong bán kính bằng ST_DWithin. */
    static final String FIND_WITHIN_RADIUS = "sql/branch/find_branches_within_radius.sql";

    /**
     * Đường dẫn câu lệnh chèn chi nhánh mới.
     */
    static final String INSERT = "sql/branch/insert_branch.sql";

    /**
     * Đường dẫn câu truy vấn chi tiết chi nhánh theo mã nghiệp vụ.
     */
    static final String FIND_BY_CODE =
            "sql/branch/find_branch_by_code.sql";

    /**
     * Ngăn khởi tạo đối tượng vì lớp chỉ cung cấp các hằng đường dẫn.
     */
    private BranchSqlPaths() {
    }
}
