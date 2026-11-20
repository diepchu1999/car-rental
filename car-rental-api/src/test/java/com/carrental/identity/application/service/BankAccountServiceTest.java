package com.carrental.identity.application.service;

import com.carrental.identity.api.CallerDirectory;
import com.carrental.identity.api.CallerRef;
import com.carrental.identity.application.command.UpdateBankAccountCommand;
import com.carrental.identity.application.port.out.*;
import com.carrental.identity.domain.*;
import com.carrental.shared.error.DomainException;
import com.carrental.shared.error.ErrorCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.Set;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class BankAccountServiceTest {
    private static final String OWNER = "TK-SELF01";
    private static final Instant NOW = Instant.parse("2026-11-19T03:00:00Z");
    private static final BankAccount BANK = new BankAccount("LOCAL", "000123", "LOCAL TEST");
    private static final ProtectedBankAccount SEALED = new ProtectedBankAccount(1, "NONCE", "CIPHER");
    private final CallerDirectory callers = mock(CallerDirectory.class);
    private final ReadAccountPort accounts = mock(ReadAccountPort.class);
    private final ReadBankAccountPort reads = mock(ReadBankAccountPort.class);
    private final WriteBankAccountPort writes = mock(WriteBankAccountPort.class);
    private final BankAccountCryptoPort crypto = mock(BankAccountCryptoPort.class);
    private final BankAccountService service = new BankAccountService(callers, accounts, reads, writes, crypto, Clock.fixed(NOW, ZoneOffset.UTC));
    @BeforeEach void prepare() {
        when(callers.current()).thenReturn(new CallerRef(OWNER, Set.of("CUSTOMER"), null));
        when(accounts.findByCode(OWNER)).thenReturn(Optional.of(account(true)));
        when(crypto.protect(BANK, OWNER)).thenReturn(SEALED);
        when(reads.findByAccountCode(OWNER)).thenReturn(Optional.of(SEALED));
        when(crypto.reveal(SEALED, OWNER)).thenReturn(BANK);
    }
    @Test void writesEncryptedAndReloadsInsideOwnerScope() {
        assertEquals(BANK.accountNumber(), service.update(new UpdateBankAccountCommand(BANK)).accountNumber());
        var order = inOrder(callers, accounts, crypto, writes, reads);
        order.verify(callers).current(); order.verify(accounts).findByCode(OWNER);
        order.verify(crypto).protect(BANK, OWNER); order.verify(writes).save(OWNER, SEALED, NOW);
        order.verify(reads).findByAccountCode(OWNER); order.verify(crypto).reveal(SEALED, OWNER);
    }
    @Test void readsWithoutWriting() {
        assertEquals(BANK.accountNumber(), service.get().accountNumber()); verifyNoInteractions(writes);
        verify(crypto).reveal(SEALED, OWNER);
    }
    @ParameterizedTest @EnumSource(value = AccountRole.class, names = "CUSTOMER", mode = EnumSource.Mode.EXCLUDE)
    void rejectsEveryNonCustomerRoleAtUseCase(AccountRole role) {
        when(callers.current()).thenReturn(new CallerRef(OWNER, Set.of(role.name()), null));
        bothFail(ErrorCode.ACCESS_DENIED); verifyNoInteractions(accounts, reads, writes, crypto);
    }
    @Test void rejectsMissingConsentBeforeBankAccess() {
        when(accounts.findByCode(OWNER)).thenReturn(Optional.of(account(false)));
        bothFail(ErrorCode.CONSENT_REQUIRED); verifyNoInteractions(reads, writes, crypto);
    }
    @Test void returnsNotFoundWithoutDecryptingWhenNotRegistered() {
        when(reads.findByAccountCode(OWNER)).thenReturn(Optional.empty());
        var error = assertThrows(DomainException.class, service::get);
        assertEquals(ErrorCode.BANK_ACCOUNT_NOT_FOUND, error.errorCode());
        assertEquals(DomainException.Category.NOT_FOUND, error.category()); verifyNoInteractions(crypto, writes);
    }
    @Test void keepsCallerFailureOutsideHttpExplicit() {
        when(callers.current()).thenThrow(new IllegalStateException("HTTP caller is required."));
        assertThrows(IllegalStateException.class, service::get);
        assertThrows(IllegalStateException.class, () -> service.update(new UpdateBankAccountCommand(BANK)));
        verifyNoInteractions(accounts, reads, writes, crypto);
    }
    private void bothFail(ErrorCode code) {
        assertEquals(code, assertThrows(DomainException.class, service::get).errorCode());
        assertEquals(code, assertThrows(DomainException.class, () -> service.update(new UpdateBankAccountCommand(BANK))).errorCode());
    }
    private Account account(boolean consent) {
        return Account.restore(OWNER, "local-test-subject", new VietnamMobileNumber("+84912345678"),
                consent ? new TermsConsent("local-test-v1", NOW) : null);
    }
}
