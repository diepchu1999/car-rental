package com.carrental.shared.api;

import com.carrental.shared.pagination.CursorPage;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;
import java.util.function.Function;

/**
 * Dữ liệu JSON phân trang theo api-guideline §8, nằm trong {@link ApiResponse}.
 *
 * @param <T> DTO của một dòng trong danh sách
 * @param items các dòng theo thứ tự của use case
 * @param nextCursor cursor của trang kế tiếp, hoặc {@code null} khi hết dữ liệu
 * @param hasMore có thể đọc trang kế tiếp tại lần truy vấn vừa xong
 */
@Schema(requiredProperties = {"items", "nextCursor", "hasMore"})
public record CursorPageResponse<T>(List<T> items, @Schema(nullable = true) String nextCursor, boolean hasMore) {
    /** Giữ nguyên danh sách đã ánh xạ cho tới khi serialize. */
    public CursorPageResponse { items = List.copyOf(items); }

    /**
     * @param <V> kiểu read model của use case
     * @param <T> kiểu DTO công khai
     * @param page trang đã được use case phân cắt
     * @param map hàm chỉ chọn trường được phép công bố của từng dòng
     * @return DTO trang giữ nguyên cursor và thứ tự đã đọc
     */
    public static <V, T> CursorPageResponse<T> fromDomain(CursorPage<V> page, Function<V, T> map) {
        return new CursorPageResponse<>(page.items().stream().map(map).toList(), page.nextCursor(), page.hasMore());
    }
}
