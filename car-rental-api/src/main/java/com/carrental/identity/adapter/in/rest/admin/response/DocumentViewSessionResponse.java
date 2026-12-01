package com.carrental.identity.adapter.in.rest.admin.response;

import com.carrental.identity.domain.DocumentRejectionReason;
import com.carrental.identity.domain.DocumentSubmissionStatus;
import com.carrental.identity.domain.DocumentType;
import com.carrental.identity.application.view.DocumentViewSessionDetail;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.time.LocalDate;

/** BR-130: dữ liệu đối chiếu chỉ trả sau kiểm quyền và audit, không có ID số hoặc phong bì mật mã. */
public record DocumentViewSessionResponse(
        String code,
        String accountCode,
        @Schema(implementation = DocumentType.class) String documentType,
        @Schema(implementation = DocumentSubmissionStatus.class) String status,
        String number,
        @Schema(nullable = true) String fullName,
        @Schema(nullable = true) LocalDate birthDate,
        LocalDate expiresOn,
        @Schema(nullable = true) String licenseClass,
        @Schema(nullable = true) Boolean automaticOnly,
        Instant submittedAt,
        @Schema(nullable = true) Instant reviewedAt,
        @Schema(nullable = true, implementation = DocumentRejectionReason.class) String rejectionCode,
        @Schema(nullable = true) String rejectionNote,
        DocumentViewImageResponse frontImage,
        DocumentViewImageResponse backImage,
        @Schema(nullable = true) LocalDate issuedOn
) {
    /** Map tường minh từ view, không trả row CSDL hoặc serialization của domain ra ngoài. */
    public static DocumentViewSessionResponse fromDomain(DocumentViewSessionDetail view) {
        var submission = view.submission();
        return new DocumentViewSessionResponse(submission.code(), view.accountCode(), submission.documentType().name(),
                submission.status().name(), view.number().value(), view.fullName(), view.birthDate(), submission.expiresOn(),
                view.licenseClass(), view.automaticOnly(), submission.submittedAt(), submission.reviewedAt(),
                submission.rejectionCode(), submission.rejectionNote(),
                DocumentViewImageResponse.fromDomain(view.frontImage()), DocumentViewImageResponse.fromDomain(view.backImage()), submission.issuedOn());
    }

    /** Che toàn bộ số giấy tờ, nhân thân, ghi chú và URL khi logger vô tình nhận DTO. */
    @Override public String toString() { return "DocumentViewSessionResponse[redacted]"; }
}
