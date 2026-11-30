package com.carrental.booking.application.command;

import com.carrental.shared.validation.Validations;

/** BR-238: không nhận tiền, thời điểm hay hạn gia hạn từ client. */
public record DeclareDepositCommand(String code) {
    public DeclareDepositCommand { code = Validations.requiredText(code, "code"); }
    public static DeclareDepositCommand from(String code) { return new DeclareDepositCommand(code); }
}
