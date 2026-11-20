package com.carrental.identity.application.port.out;

import com.carrental.identity.domain.ProtectedBankAccount;
import java.util.Optional;

/** Đọc phong bì theo chủ, không giải mã trong adapter CSDL. */
public interface ReadBankAccountPort { Optional<ProtectedBankAccount> findByAccountCode(String accountCode); }
