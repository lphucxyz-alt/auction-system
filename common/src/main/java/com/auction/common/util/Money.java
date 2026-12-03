package com.auction.common.util;

public final class Money {
    public static final long MAX_VND = 1_000_000_000_000_000L;

    private Money() {}

    public static long parseVnd(String text) {
        if (text == null || text.trim().isEmpty()) {
            throw new IllegalArgumentException("Số tiền không được để trống!");
        }
        try {
            long val = Long.parseLong(text.trim());
            if (val <= 0 || val > MAX_VND) {
                throw new IllegalArgumentException("Số tiền phải nằm trong khoảng 1 đến 1.000.000.000.000.000 VNĐ!");
            }
            return val;
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Số tiền không hợp lệ, phải là số nguyên: " + text);
        }
    }

    public static void requireValidVnd(double value) {
        if (!Double.isFinite(value) || value <= 0 || value > MAX_VND || value != Math.rint(value)) {
            throw new IllegalArgumentException("Số tiền phải là số nguyên dương hợp lệ và không vượt quá 10^15 VNĐ!");
        }
    }
}