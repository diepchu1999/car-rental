package com.carrental.payment.application.service;

import com.carrental.audit.api.AuditDirectory;
import com.carrental.audit.api.PaymentReceiptAudit;
import com.carrental.branch.api.BranchDirectory;
import com.carrental.identity.api.CallerDirectory;
import com.carrental.identity.api.CallerRef;
import com.carrental.payment.application.command.RecordReceiptCommand;
import com.carrental.payment.application.port.in.RecordReceiptUseCase;
import com.carrental.payment.application.port.out.*;
import com.carrental.payment.application.view.ReceiptDetail;
import com.carrental.payment.application.view.ReceiptRecordingResult;
import com.carrental.payment.domain.PaymentReceipt;
import com.carrental.payment.domain.ReceiptIdempotency;
import com.carrental.payment.domain.ReceiptInput;
import com.carrental.shared.error.DomainException;
import com.carrental.shared.error.ErrorCode;
import java.time.Clock;
import java.time.temporal.ChronoUnit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** BR-213/217/239: ghi tiền + audit cùng commit với transaction ngoài; không đổi trạng thái đơn ở payment. */
@Service
class ReceiptCommandService implements RecordReceiptUseCase {
    private static final int MAX_CODE_ATTEMPTS = 5; // Retry kỹ thuật như các mã nghiệp vụ hiện có.
    private final CallerDirectory callers;
    private final BranchDirectory branches;
    private final WriteReceiptIdempotencyPort keys;
    private final WriteReceiptPort writes;
    private final WriteBookingLedgerPort ledger;
    private final ReadReceiptPort reads;
    private final GenerateLedgerCodePort codes;
    private final AuditDirectory audit;
    private final Clock clock;

    ReceiptCommandService(CallerDirectory callers, BranchDirectory branches, WriteReceiptIdempotencyPort keys,
            WriteReceiptPort writes, WriteBookingLedgerPort ledger, ReadReceiptPort reads, GenerateLedgerCodePort codes, AuditDirectory audit, Clock clock) {
        this.callers = callers; this.branches = branches; this.keys = keys; this.writes = writes;
        this.ledger = ledger; this.reads = reads; this.codes = codes; this.audit = audit; this.clock = clock;
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public ReceiptRecordingResult record(RecordReceiptCommand command) {
        var caller = callers.current();
        var input = command.input();
        var role = authorize(caller, input);
        ledger.lock(input.bookingCode());
        var at = clock.instant().truncatedTo(ChronoUnit.MICROS);
        var proposed = ReceiptIdempotency.create(caller.accountCode(), command.idempotencyKey(), input, codes.next(at), at);
        var claim = keys.claim(proposed);
        if (!claim.newlyClaimed()) {
            if (!claim.record().requestHash().equals(proposed.requestHash())) {
                throw DomainException.conflict(ErrorCode.IDEMPOTENCY_KEY_REUSED);
            }
            return result(claim.record().receiptCode(), false);
        }
        var code = proposed.receiptCode();
        for (int attempt = 0; attempt < MAX_CODE_ATTEMPTS; attempt++) {
            if (writes.tryInsertCode(code)) {
                if (!code.equals(proposed.receiptCode())) keys.replaceCode(proposed, code);
                // Sau chờ khoá, ghi thời gian thao tác thực; không lấy mốc do client gửi.
                var receipt = new PaymentReceipt(code, input, caller.accountCode(), role,
                        clock.instant().truncatedTo(ChronoUnit.MICROS));
                writes.insert(receipt);
                audit.recordPaymentReceipt(new PaymentReceiptAudit(caller.accountCode(), input.customerAccountCode(),
                        code, input.bookingCode(), input.amount(), receipt.recordedAt(), command.requestId(), role, input.overrideReason()));
                return result(code, true);
            }
            code = codes.next(at);
        }
        throw new IllegalStateException("Payment code generation exhausted its retry limit.");
    }

    private ReceiptRecordingResult result(String code, boolean newlyRecorded) {
        var receipt = reads.findByCode(code).orElseThrow(() -> new IllegalStateException("Receipt result could not be reloaded."));
        return new ReceiptRecordingResult(ReceiptDetail.from(receipt), newlyRecorded);
    }

    /** Kiểm lại quyền cả khi replay; người bị thu hồi quyền không được đọc lại kết quả cũ. */
    private String authorize(CallerRef caller, ReceiptInput input) {
        String role;
        if (caller.hasRole("ADMIN")) role = "ADMIN";
        else if (caller.hasRole("ACCOUNTANT")) role = "ACCOUNTANT";
        else if (caller.hasRole("BRANCH_MANAGER")) {
            role = "BRANCH_MANAGER";
            if (caller.branchId() == null || !branches.findById(caller.branchId())
                    .map(branch -> branch.code().equals(input.branchCode())).orElse(false)) {
                throw DomainException.forbidden(ErrorCode.ACCESS_DENIED);
            }
            if (input.overrideReason() == null || input.overrideReason().isBlank()) {
                throw DomainException.ruleViolation(ErrorCode.PAYMENT_OVERRIDE_REASON_REQUIRED);
            }
        } else throw DomainException.forbidden(ErrorCode.ACCESS_DENIED);
        if (!role.equals("BRANCH_MANAGER") && input.overrideReason() != null) {
            throw DomainException.invalidInput("Override reason is only accepted for a branch manager.");
        }
        return role;
    }
}
