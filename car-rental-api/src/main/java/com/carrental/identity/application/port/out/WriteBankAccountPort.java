package com.carrental.identity.application.port.out;

import com.carrental.identity.domain.ProtectedBankAccount;
import java.time.Instant;

/** BR-214: ghi nguyên tử một tài khoản ngân hàng cho một chủ, trong transaction use case. */
public interface WriteBankAccountPort { void save(String accountCode, ProtectedBankAccount bankAccount, Instant updatedAt); }
