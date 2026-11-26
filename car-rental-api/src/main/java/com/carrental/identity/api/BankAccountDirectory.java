package com.carrental.identity.api;

/** BR-214: kiểm đã đăng ký, không xuất số tài khoản hoặc dữ liệu mã hoá khỏi identity. */
public interface BankAccountDirectory { boolean exists(String accountCode); }
