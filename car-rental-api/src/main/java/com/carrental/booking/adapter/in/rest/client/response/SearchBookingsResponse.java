package com.carrental.booking.adapter.in.rest.client.response;

import com.carrental.booking.application.view.BookingDisplayPage;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/** Trang lịch sử đơn theo api-guideline §8; nextCursor null khi lần đọc này không còn trang sau. */
@Schema(requiredProperties = {"items", "nextCursor", "hasMore"})
public record SearchBookingsResponse(
        List<BookingListItemResponse> items,
        @Schema(nullable = true) String nextCursor,
        boolean hasMore
) {
    /** Không cho thay danh sách sau khi response được tạo. */
    public SearchBookingsResponse { items = List.copyOf(items); }

    /** Chuyển từng read model sang DTO, giữ nguyên metadata do application xác định. */
    public static SearchBookingsResponse fromDisplay(BookingDisplayPage page) {
        return new SearchBookingsResponse(page.items().stream().map(BookingListItemResponse::fromDisplay).toList(),
                page.nextCursor(), page.hasMore());
    }
}
