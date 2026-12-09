package com.carrental.booking.application.view;

import java.util.List;

/** Cùng trang đơn đã chọn, kèm thông tin hiển thị cho từng đơn. */
public record BookingDisplayPage(List<BookingDisplay<BookingListItem>> items, String nextCursor, boolean hasMore) {
    /** Giữ danh sách bất biến trong kết quả application. */
    public BookingDisplayPage { items = List.copyOf(items); }
}
