package com.auction.common.util;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class MoneyTest {

    @Test
    void parseVndAcceptsValidWholeAmounts() {
        assertEquals(1L, Money.parseVnd("1"));
        assertEquals(125000L, Money.parseVnd(" 125000 "));
        assertEquals(Money.MAX_VND, Money.parseVnd(
                String.valueOf(Money.MAX_VND)));
    }

    @Test
    void parseVndRejectsNullBlankAndNonIntegerText() {
        assertThrows(IllegalArgumentException.class,
                () -> Money.parseVnd(null));
        assertThrows(IllegalArgumentException.class,
                () -> Money.parseVnd(" "));
        assertThrows(IllegalArgumentException.class,
                () -> Money.parseVnd("1.5"));
        assertThrows(IllegalArgumentException.class,
                () -> Money.parseVnd("1,000"));
        assertThrows(IllegalArgumentException.class,
                () -> Money.parseVnd("abc"));
    }

    @Test
    void parseVndRejectsAmountsOutsideAllowedRange() {
        assertThrows(IllegalArgumentException.class,
                () -> Money.parseVnd("0"));
        assertThrows(IllegalArgumentException.class,
                () -> Money.parseVnd("-1"));
        assertThrows(IllegalArgumentException.class,
                () -> Money.parseVnd("1000000000000001"));
    }

    @Test
    void requireValidVndAcceptsValidWholeAmounts() {
        assertDoesNotThrow(() -> Money.requireValidVnd(1));
        assertDoesNotThrow(() -> Money.requireValidVnd(125000));
        assertDoesNotThrow(() ->
                Money.requireValidVnd((double) Money.MAX_VND));
    }

    @Test
    void requireValidVndRejectsInvalidAmounts() {
        assertThrows(IllegalArgumentException.class,
                () -> Money.requireValidVnd(0));
        assertThrows(IllegalArgumentException.class,
                () -> Money.requireValidVnd(-1));
        assertThrows(IllegalArgumentException.class,
                () -> Money.requireValidVnd(10.5));
        assertThrows(IllegalArgumentException.class,
                () -> Money.requireValidVnd(Double.NaN));
        assertThrows(IllegalArgumentException.class,
                () -> Money.requireValidVnd(Double.POSITIVE_INFINITY));
        assertThrows(IllegalArgumentException.class,
                () -> Money.requireValidVnd(1.0E15 + 1));
    }
}

