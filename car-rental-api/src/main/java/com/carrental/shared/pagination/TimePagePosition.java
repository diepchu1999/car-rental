package com.carrental.shared.pagination;

import java.time.Instant;

/**
 * Khoá trang theo mốc bất biến và mã công khai.
 *
 * @param time thời điểm UTC đã lưu với độ chính xác micro giây
 * @param code mã nghiệp vụ ổn định dùng phân thứ tự các dòng trùng mốc
 */
public record TimePagePosition(Instant time, String code) {
    private static final Instant MIN = Instant.parse("0001-01-01T00:00:00Z");
    private static final Instant MAX = Instant.parse("9999-12-31T23:59:59.999999Z");

    /** Giữ mốc trong phạm vi ngày API và mã trong bảng chữ ASCII của cursor. */
    public TimePagePosition {
        if (time == null || time.getNano() % 1000 != 0 || time.isBefore(MIN) || time.isAfter(MAX)
                || code == null || !code.matches("[A-Z0-9-]{1,32}")) {
            throw new IllegalArgumentException("Invalid cursor position.");
        }
    }
}
