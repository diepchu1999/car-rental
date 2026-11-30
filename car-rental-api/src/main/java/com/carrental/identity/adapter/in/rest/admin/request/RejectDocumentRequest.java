package com.carrental.identity.adapter.in.rest.admin.request;

import com.carrental.identity.domain.DocumentRejectionReason;
import com.fasterxml.jackson.annotation.JsonAnySetter;
import com.carrental.shared.error.DomainException;
import io.swagger.v3.oas.annotations.media.Schema;

/** BR-130: JSON thô chỉ có mã lý do và ghi chú tùy chọn; command kiểm giá trị nghiệp vụ. */
@Schema(requiredProperties = {"rejectionCode"})
public record RejectDocumentRequest(
        @Schema(implementation = DocumentRejectionReason.class) String rejectionCode,
        @Schema(nullable = true) String rejectionNote
) {
    /** Không nhận chủ, reviewer, reviewedAt hoặc trạng thái từ client. */
    @JsonAnySetter
    public void rejectUnknownField(String name, Object value) {
        throw DomainException.invalidInput("Unsupported document rejection field.");
    }

    /** Ghi chú có thể chứa dữ liệu nhạy cảm nên không dùng toString mặc định của record. */
    @Override public String toString() { return "RejectDocumentRequest[redacted]"; }
}
