package com.carrental.branch.api;

/** Thông tin nơi nhận xe công khai theo BR-808, đọc theo giá trị hiện tại. */
public record BranchDisplayRef(String code, String name, String address) { }
