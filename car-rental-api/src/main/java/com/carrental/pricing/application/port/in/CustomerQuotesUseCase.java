package com.carrental.pricing.application.port.in;

import com.carrental.pricing.application.command.CreateQuoteCommand;
import com.carrental.pricing.application.query.GetQuoteQuery;
import com.carrental.pricing.application.view.QuoteDisplay;

/** Báo giá của khách cùng dữ liệu hiển thị BR-808. */
public interface CustomerQuotesUseCase {
    /** Tạo và bổ sung thông tin hiển thị hiện tại vào kết quả. */
    QuoteDisplay create(CreateQuoteCommand command);

    /** Đọc báo giá của đúng khách và bổ sung thông tin hiển thị hiện tại. */
    QuoteDisplay get(GetQuoteQuery query);
}
