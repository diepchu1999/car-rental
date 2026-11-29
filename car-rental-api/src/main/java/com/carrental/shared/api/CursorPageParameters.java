package com.carrental.shared.api;

import com.carrental.shared.error.DomainException;
import com.carrental.shared.pagination.CursorPageQuery;
import java.util.Set;
import org.springframework.util.MultiValueMap;

/** Biên HTTP của hai hàng chờ, chỉ nhận một giá trị cho limit/cursor. */
public final class CursorPageParameters {
    private static final Set<String> FIELDS = Set.of("limit", "cursor");
    private CursorPageParameters() { }

    /**
     * @param parameters query string từ biên HTTP
     * @return tham số phân trang đã kiểm và áp mặc định
     * @throws DomainException nếu có tham số lạ, lặp, rỗng hoặc sai định dạng
     */
    public static CursorPageQuery toQuery(MultiValueMap<String, String> parameters) {
        parameters.forEach((name, values) -> {
            if (!FIELDS.contains(name)) throw DomainException.invalidInput("Unsupported query parameter.");
            if (values.size() != 1 || values.getFirst() == null || values.getFirst().isBlank()) {
                throw DomainException.invalidInput("Query parameters must have exactly one non-blank value.");
            }
        });
        var value = parameters.getFirst("limit");
        try {
            return new CursorPageQuery(value == null ? null : Integer.valueOf(value), parameters.getFirst("cursor"));
        } catch (NumberFormatException failure) {
            throw DomainException.invalidInput("limit has an invalid format.");
        }
    }
}
