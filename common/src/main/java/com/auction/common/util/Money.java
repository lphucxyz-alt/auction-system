
package com.auction.common.util;

public final class Money {

    public static final long MAX_VND = 1_000_000_000_000_000L;

    private Money() {
    }

    public static long parseVnd(String text) {
        if (text == null || text.isBlank()) {
            throw new IllegalArgumentException(
                    "VND amount cannot be empty");
        }

        final long amount;

        try {
            amount = Long.parseLong(text.trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(
                    "VND amount must be a whole number", e);
        }

        if (amount <= 0 || amount > MAX_VND) {
            throw new IllegalArgumentException(
                    "VND amount must be between 1 and " + MAX_VND);
        }

        return amount;
    }

    public static void requireValidVnd(double value) {
        if (!Double.isFinite(value)
                || value <= 0
                || value > MAX_VND
                || value != Math.rint(value)) {

            throw new IllegalArgumentException(
                    "VND amount must be a positive whole number "
                            + "not greater than " + MAX_VND);
        }
    }
}
