package com.carrental.identity.application.port.in;

/** Cổng nội bộ kiểm điều kiện BR-214 theo mã tài khoản tin cậy từ module gọi. */
public interface CheckBankAccountUseCase { boolean exists(String accountCode); }
