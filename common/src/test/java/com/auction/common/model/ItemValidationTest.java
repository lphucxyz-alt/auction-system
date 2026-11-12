
package com.auction.common.model;

import com.auction.common.util.Money;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ItemValidationTest {

    @Test
    void shouldRejectNullOrBlankName() {
        assertThrows(IllegalArgumentException.class,
                () -> new Electronics(null, "Description", 1000L, 0));

        assertThrows(IllegalArgumentException.class,
                () -> new Electronics("", "Description", 1000L, 0));

        assertThrows(IllegalArgumentException.class,
                () -> new Electronics("   ", "Description", 1000L, 0));
    }

    @Test
    void shouldRejectNameLongerThan120Characters() {
        String name = "A".repeat(121);

        assertThrows(IllegalArgumentException.class,
                () -> new Electronics(name, "Description", 1000L, 0));
    }

    @Test
    void shouldAcceptNameWith120Characters() {
        String name = "A".repeat(120);

        Item item = new Electronics(name, "Description", 1000L, 0);

        assertEquals(120, item.getName().length());
    }

    @Test
    void shouldRejectNullDescription() {
        assertThrows(IllegalArgumentException.class,
                () -> new Electronics("Laptop", null, 1000L, 0));
    }

    @Test
    void shouldRejectDescriptionLongerThan4000Characters() {
        String description = "A".repeat(4001);

        assertThrows(IllegalArgumentException.class,
                () -> new Electronics("Laptop", description, 1000L, 0));
    }

    @Test
    void shouldAcceptDescriptionWith4000Characters() {
        String description = "A".repeat(4000);

        Item item = new Electronics("Laptop", description, 1000L, 0);

        assertEquals(4000, item.getDescription().length());
    }

    @Test
    void shouldRejectZeroOrNegativePrice() {
        assertThrows(IllegalArgumentException.class,
                () -> new Electronics("Laptop", "Description", 0L, 0));

        assertThrows(IllegalArgumentException.class,
                () -> new Electronics("Laptop", "Description", -1L, 0));
    }

    @Test
    void shouldRejectPriceAboveMaximum() {
        assertThrows(IllegalArgumentException.class,
                () -> new Electronics("Laptop", "Description",
                        Money.MAX_VND + 1L, 0));
    }
}
