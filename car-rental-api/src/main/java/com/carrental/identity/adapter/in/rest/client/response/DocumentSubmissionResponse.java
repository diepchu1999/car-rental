package com.carrental.identity.adapter.in.rest.client.response;

import com.carrental.identity.domain.DocumentSubmissionStatus;
import com.carrental.identity.domain.DocumentType;
import com.carrental.identity.application.view.DocumentSubmissionDetail;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.time.LocalDate;

/** Kết quả nộp BR-130; chỉ mã nghiệp vụ và metadata, không mang số, tên, ngày sinh hoặc tham chiếu ảnh. */
public record DocumentSubmissionResponse(
        String code,
        @Schema(implementation = DocumentType.class) String documentType,
        @Schema(implementation = DocumentSubmissionStatus.class) String status,
        LocalDate expiresOn,
        Instant submittedAt,
        @Schema(nullable = true) LocalDate issuedOn
) {
    /** Map view đã reload sau transaction; không tự gán trạng thái hoặc thời điểm ở REST. */
    public static DocumentSubmissionResponse fromDomain(DocumentSubmissionDetail view) {
        return new DocumentSubmissionResponse(view.code(), view.documentType().name(), view.status().name(),
                view.expiresOn(), view.submittedAt(), view.issuedOn());
    }

    /** Che metadata hồ sơ nếu logger vô tình nhận response. */
    @Override public String toString() { return "DocumentSubmissionResponse[redacted]"; }
}
