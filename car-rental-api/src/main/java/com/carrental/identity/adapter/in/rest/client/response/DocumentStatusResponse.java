package com.carrental.identity.adapter.in.rest.client.response;

import com.carrental.identity.domain.DocumentRejectionReason;
import com.carrental.identity.domain.DocumentSubmissionStatus;
import com.carrental.identity.domain.DocumentType;
import com.carrental.identity.application.view.DocumentStatusDetail;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.time.LocalDate;

/** BR-130: metadata theo dõi và lý do từ chối của chủ; không có số giấy tờ, ID hoặc ảnh. */
public record DocumentStatusResponse(
        String code,
        @Schema(implementation = DocumentType.class) String documentType,
        @Schema(implementation = DocumentSubmissionStatus.class) String status,
        LocalDate expiresOn,
        Instant submittedAt,
        @Schema(nullable = true) Instant reviewedAt,
        @Schema(nullable = true, implementation = DocumentRejectionReason.class) String rejectionCode,
        @Schema(nullable = true) String rejectionNote,
        @Schema(nullable = true) LocalDate issuedOn
) {
    /** Map view thành hợp đồng API, không trả row CSDL hoặc enum nội bộ trực tiếp. */
    public static DocumentStatusResponse fromDomain(DocumentStatusDetail view) {
        return new DocumentStatusResponse(view.code(), view.documentType().name(), view.status().name(),
                view.expiresOn(), view.submittedAt(), view.reviewedAt(), view.rejectionCode(), view.rejectionNote(), view.issuedOn());
    }

    /** Ghi chú tự do có thể chứa dữ liệu cá nhân, luôn che khi in DTO. */
    @Override public String toString() { return "DocumentStatusResponse[redacted]"; }
}
