package com.carrental.shared.pagination;

import java.util.List;
import java.util.function.Function;

/**
 * Kết quả bất biến gửi từ use case về biên API.
 *
 * @param <T> kiểu dữ liệu của một dòng
 * @param items dòng trong trang, theo đúng thứ tự của truy vấn
 * @param nextCursor cursor tiếp tục, hoặc {@code null} ở trang cuối
 * @param hasMore còn dòng phía sau tại thời điểm truy vấn trang này
 */
public record CursorPage<T>(List<T> items, String nextCursor, boolean hasMore) {
    /** Sao danh sách để bên gọi không thể thay đổi thứ tự hoặc nội dung trang. */
    public CursorPage { items = List.copyOf(items); }

    /**
     * Adapter lấy dư một dòng để biết còn trang sau. Cursor lấy từ dòng cuối thực sự trả về.
     *
     * @param <T> kiểu dữ liệu của một dòng
     * @param rows tối đa {@code limit + 1} dòng đã sắp thứ tự
     * @param limit số dòng yêu cầu, đã kiểm hợp lệ
     * @param nextAt hàm tạo cursor từ dòng cuối trang
     * @return trang kèm cursor khi còn dữ liệu ở phía sau
     */
    public static <T> CursorPage<T> fromFetched(List<T> rows, int limit, Function<T, String> nextAt) {
        boolean hasMore = rows.size() > limit;
        var items = rows.subList(0, Math.min(limit, rows.size()));
        return new CursorPage<>(items, hasMore ? nextAt.apply(items.getLast()) : null, hasMore);
    }
}
