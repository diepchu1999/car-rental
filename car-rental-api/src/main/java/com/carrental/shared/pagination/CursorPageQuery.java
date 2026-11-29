package com.carrental.shared.pagination;

import com.carrental.shared.error.DomainException;

/**
 * Đầu vào phân trang đã kiểm theo api-guideline §8.
 *
 * @param limit số hàng mỗi trang, mặc định 20, từ 1 tới 100
 * @param cursor vị trí tiếp tục của trang trước, hoặc {@code null} cho trang đầu
 */
public record CursorPageQuery(Integer limit, String cursor) {
    /** Chỉ dùng mặc định khi thiếu limit. Cursor rỗng hoặc quá dài là lỗi đầu vào. */
    public CursorPageQuery {
        limit = limit == null ? 20 : limit;
        if (limit < 1 || limit > 100) throw DomainException.invalidInput("limit must be between 1 and 100.");
        if (cursor != null && (cursor.isBlank() || cursor.length() > 256)) {
            throw DomainException.invalidInput("cursor is invalid.");
        }
    }
}
