package com.carrental.payment.application.service;

import com.carrental.audit.api.AuditDirectory;
import com.carrental.audit.api.BankAccountViewAudit;
import com.carrental.audit.api.RefundCompletionAudit;
import com.carrental.identity.api.BankAccountDirectory;
import com.carrental.identity.api.CallerDirectory;
import com.carrental.identity.api.CallerRef;
import com.carrental.identity.api.RefundBankAccountDirectory;
import com.carrental.payment.application.command.CompleteRefundCommand;
import com.carrental.payment.application.command.PrepareRefundDestinationCommand;
import com.carrental.payment.application.port.in.CompleteRefundUseCase;
import com.carrental.payment.application.port.in.PrepareRefundDestinationUseCase;
import com.carrental.payment.application.port.out.GenerateLedgerCodePort;
import com.carrental.payment.application.port.out.ReadRefundCompletionPort;
import com.carrental.payment.application.port.out.ReadRefundDuePort;
import com.carrental.payment.application.port.out.WriteRefundCompletionPort;
import com.carrental.payment.application.port.out.WriteRefundDestinationPort;
import com.carrental.payment.application.view.RefundCompletionDetail;
import com.carrental.payment.application.view.RefundDestinationDetail;
import com.carrental.payment.domain.RefundCompletion;
import com.carrental.payment.domain.RefundCompletionKey;
import com.carrental.payment.domain.RefundDestinationSnapshot;
import com.carrental.payment.domain.RefundDue;
import com.carrental.shared.error.DomainException;
import com.carrental.shared.error.ErrorCode;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** BR-213/215: chuẩn bị đúng dữ liệu chuyển tay và ghi hoàn thành cùng audit. */
@Service
class RefundCompletionCommandService implements PrepareRefundDestinationUseCase, CompleteRefundUseCase {
    private static final int MAX_CODE_ATTEMPTS = 5;
    private final CallerDirectory callers;
    private final BankAccountDirectory bankAccounts;
    private final RefundBankAccountDirectory destinationAccounts;
    private final ReadRefundDuePort dues;
    private final ReadRefundCompletionPort reads;
    private final WriteRefundCompletionPort writes;
    private final WriteRefundDestinationPort snapshots;
    private final GenerateLedgerCodePort codes;
    private final AuditDirectory audit;
    private final Clock clock;

    /** Lắp các cổng danh tính, sổ tiền, audit và đồng hồ để giữ giao dịch ở application. */
    RefundCompletionCommandService(CallerDirectory callers, BankAccountDirectory bankAccounts,
            RefundBankAccountDirectory destinationAccounts, ReadRefundDuePort dues, ReadRefundCompletionPort reads,
            WriteRefundCompletionPort writes, WriteRefundDestinationPort snapshots, GenerateLedgerCodePort codes,
            AuditDirectory audit, Clock clock) {
        this.callers = callers;
        this.bankAccounts = bankAccounts;
        this.destinationAccounts = destinationAccounts;
        this.dues = dues;
        this.reads = reads;
        this.writes = writes;
        this.snapshots = snapshots;
        this.codes = codes;
        this.audit = audit;
        this.clock = clock;
    }

    /** BR-214: lưu bản sao và audit cùng giao dịch trước khi trả thông tin chuyển. */
    @Override
    @Transactional
    public RefundDestinationDetail prepare(PrepareRefundDestinationCommand command) {
        var caller = callers.current();
        authorizedRole(caller);
        var due = requireDue(command.refundCode());
        if (reads.findByRefundCode(due.code()).isPresent()) {
            throw DomainException.conflict(ErrorCode.REFUND_ALREADY_COMPLETED);
        }
        var customer = due.context().customerAccountCode();
        var bank = destinationAccounts.findDestination(customer)
                .orElseThrow(() -> DomainException.ruleViolation(ErrorCode.BANK_ACCOUNT_REQUIRED));
        var reference = UUID.randomUUID();
        var at = now();
        snapshots.insert(new RefundDestinationSnapshot(reference, due.code(), bank.keyVersion(), bank.nonceBase64(),
                bank.ciphertextBase64(), caller.accountCode(), at));
        audit.recordBankAccountView(new BankAccountViewAudit(caller.accountCode(), customer, due.code(), at,
                command.requestId()));
        return new RefundDestinationDetail(reference, due.code(), due.amount(), bank.bankCode(), bank.accountNumber(), bank.accountHolder());
    }

    /** Chiếm key trước khi ghi. Bản đã hoàn, audit và key cùng commit hoặc cùng quay lui. */
    @Override
    @Transactional
    public RefundCompletionDetail complete(CompleteRefundCommand command) {
        var caller = callers.current();
        var role = authorizedRole(caller);
        var due = requireDue(command.refundCode());
        var key = RefundCompletionKey.create(caller.accountCode(), command.idempotencyKey(), due.code(),
                command.destinationReference(), now());
        var previous = writes.claim(key);
        if (previous.isPresent()) {
            if (!previous.orElseThrow().equals(key.requestHash())) {
                throw DomainException.conflict(ErrorCode.IDEMPOTENCY_KEY_REUSED);
            }
            return reload(due.code());
        }
        // Kiểm tồn tại để trả đúng lỗi BR-215. Phong bì ghi sổ vẫn lấy từ bản đã chuẩn bị.
        if (!bankAccounts.exists(due.context().customerAccountCode())) {
            throw DomainException.ruleViolation(ErrorCode.BANK_ACCOUNT_REQUIRED);
        }
        var at = now();
        var completion = new RefundCompletion(reserveCode(at), due.code(), command.destinationReference(),
                caller.accountCode(), role, at);
        if (!writes.insert(completion)) {
            throw DomainException.invalidInput("The destination reference does not belong to this refund.");
        }
        audit.recordRefundCompletion(new RefundCompletionAudit(caller.accountCode(), due.context().customerAccountCode(),
                completion.code(), due.context().bookingCode(), due.amount(), at, command.requestId(), role));
        return reload(due.code());
    }

    private RefundDue requireDue(String code) {
        return dues.findByCode(code).orElseThrow(() -> DomainException.notFound(ErrorCode.REFUND_NOT_FOUND));
    }

    private RefundCompletionDetail reload(String code) {
        return reads.findByRefundCode(code)
                .orElseThrow(() -> new IllegalStateException("The refund completion could not be reloaded."));
    }

    private String reserveCode(Instant at) {
        for (int attempt = 0; attempt < MAX_CODE_ATTEMPTS; attempt++) {
            var code = codes.next(at);
            if (writes.tryInsertCode(code)) return code;
        }
        throw new IllegalStateException("Payment code generation exhausted its retry limit.");
    }

    private Instant now() {
        return clock.instant().truncatedTo(ChronoUnit.MICROS);
    }

    private static String authorizedRole(CallerRef caller) {
        if (caller.hasRole("ADMIN")) return "ADMIN";
        if (caller.hasRole("ACCOUNTANT")) return "ACCOUNTANT";
        throw DomainException.forbidden(ErrorCode.ACCESS_DENIED);
    }
}
