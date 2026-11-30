package com.carrental.identity.application.service;

import com.carrental.identity.api.CallerDirectory;
import com.carrental.identity.application.command.UpdateBankAccountCommand;
import com.carrental.identity.application.port.in.GetBankAccountUseCase;
import com.carrental.identity.application.port.in.UpdateBankAccountUseCase;
import com.carrental.identity.application.port.out.BankAccountCryptoPort;
import com.carrental.identity.application.port.out.ReadAccountPort;
import com.carrental.identity.application.port.out.ReadBankAccountPort;
import com.carrental.identity.application.port.out.WriteBankAccountPort;
import com.carrental.identity.application.view.BankAccountDetail;
import com.carrental.shared.error.DomainException;
import com.carrental.shared.error.ErrorCode;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.Clock;
import java.time.temporal.ChronoUnit;

/** BR-214/120: quyền ở use case, giải mã chỉ sau khi xác định đúng khách và consent. */
@Service
class BankAccountService implements GetBankAccountUseCase, UpdateBankAccountUseCase {
    private final CallerDirectory callers;
    private final ReadAccountPort accounts;
    private final ReadBankAccountPort reads;
    private final WriteBankAccountPort writes;
    private final BankAccountCryptoPort crypto;
    private final Clock clock;

    BankAccountService(CallerDirectory callers, ReadAccountPort accounts, ReadBankAccountPort reads,
                       WriteBankAccountPort writes, BankAccountCryptoPort crypto, Clock clock) {
        this.callers = callers; this.accounts = accounts; this.reads = reads;
        this.writes = writes; this.crypto = crypto; this.clock = clock;
    }

    @Override @Transactional(readOnly = true)
    public BankAccountDetail get() { return load(requireCustomer()); }

    /** UPSERT giữ khoá tới sau reload/commit; không đọc trước để quyết định INSERT hay UPDATE. */
    @Override @Transactional
    public BankAccountDetail update(UpdateBankAccountCommand command) {
        String owner = requireCustomer();
        writes.save(owner, crypto.protect(command.bankAccount(), owner), clock.instant().truncatedTo(ChronoUnit.MICROS));
        return load(owner);
    }

    private BankAccountDetail load(String owner) {
        var encrypted = reads.findByAccountCode(owner)
                .orElseThrow(() -> DomainException.notFound(ErrorCode.BANK_ACCOUNT_NOT_FOUND));
        return BankAccountDetail.from(crypto.reveal(encrypted, owner));
    }

    private String requireCustomer() {
        var caller = callers.current();
        if (!caller.hasRole("CUSTOMER")) throw DomainException.forbidden(ErrorCode.ACCESS_DENIED);
        var account = accounts.findByCode(caller.accountCode())
                .orElseThrow(() -> DomainException.notFound(ErrorCode.ACCOUNT_NOT_FOUND));
        if (!caller.accountCode().equals(account.code())) throw new IllegalStateException("Account lookup is inconsistent.");
        if (account.consent().isEmpty()) throw DomainException.forbidden(ErrorCode.CONSENT_REQUIRED);
        return account.code();
    }
}
