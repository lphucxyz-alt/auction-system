
package com.auction.common.model;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ItemFactoryTest {

    @Test
    void shouldCreateElectronics() {
        Item item = ItemFactory.createItem(
                "electronics", "Laptop", "Laptop hoc tap", 15000000
        );

        assertInstanceOf(Electronics.class, item);
        assertEquals("Laptop", item.getName());
        assertEquals("Laptop hoc tap", item.getDescription());
        assertEquals(15000000, item.getStartingPrice());
    }

    @Test
    void shouldCreateArt() {
        Item item = ItemFactory.createItem(
                "art", "Painting", "A painting", 2000000
        );

        assertInstanceOf(Art.class, item);
        assertEquals("Unknown", ((Art) item).getArtist());
    }

    @Test
    void shouldCreateVehicle() {
        Item item = ItemFactory.createItem(
                "vehicle", "Car", "A car", 500000000
        );

        assertInstanceOf(Vehicle.class, item);
        assertEquals(0L, ((Vehicle) item).getMileage());
    }

    @Test
    void shouldCreateItemsWithCustomProperties() {
        Item art = ItemFactory.createItem(
                "art", "Painting", "Oil painting",
                2000000, "Nguyen Van A", 0L, 0
        );

        Item vehicle = ItemFactory.createItem(
                "vehicle", "Car", "Used car",
                500000000, "Unknown", 50000L, 0
        );

        Item electronics = ItemFactory.createItem(
                "electronics", "Laptop", "Gaming laptop",
                30000000, "Unknown", 0L, 24
        );

        assertEquals("Nguyen Van A", ((Art) art).getArtist());
        assertEquals(50000L, ((Vehicle) vehicle).getMileage());
        assertEquals(24, ((Electronics) electronics).getWarrantyMonths());
    }
    @Test
    void shouldAcceptDifferentLetterCases() {
        Item item = ItemFactory.createItem(
                "ELECTRONICS", "Laptop", "Laptop", 15000000
        );

        assertInstanceOf(Electronics.class, item);
    }

    @Test
    void shouldAcceptTypeWithSpaces() {
        Item item = ItemFactory.createItem(
                "  vehicle  ", "Car", "A car", 500000000
        );

        assertInstanceOf(Vehicle.class, item);
    }

    @Test
    void shouldRejectUnknownType() {
        assertThrows(
                IllegalArgumentException.class,
                () -> ItemFactory.createItem(
                        "food", "Apple", "An apple", 10000
                )
        );
    }

    @Test
    void shouldRejectNullType() {
        assertThrows(
                IllegalArgumentException.class,
                () -> ItemFactory.createItem(
                        null, "Laptop", "Laptop", 15000000
                )
        );
    }

    @Test
    void shouldRejectBlankType() {
        assertThrows(
                IllegalArgumentException.class,
                () -> ItemFactory.createItem(
                        "   ", "Laptop", "Laptop", 15000000
                )
        );
    }

    @Test
    void shouldRejectInvalidStartingPrice() {
        assertThrows(
                IllegalArgumentException.class,
                () -> ItemFactory.createItem(
                        "electronics", "Laptop", "Laptop", -100
                )
        );
    }

    @Test
    void shouldRejectBlankArtist() {
        assertThrows(
                IllegalArgumentException.class,
                () -> ItemFactory.createItem(
                        "art", "Painting", "A painting",
                        2000000, "   ", 0L, 0
                )
        );
    }

    @Test
    void shouldRejectNegativeMileage() {
        assertThrows(
                IllegalArgumentException.class,
                () -> ItemFactory.createItem(
                        "vehicle", "Car", "A car",
                        500000000, "Unknown", -1L, 0
                )
        );
    }

    @Test
    void shouldRejectNegativeWarranty() {
        assertThrows(
                IllegalArgumentException.class,
                () -> ItemFactory.createItem(
                        "electronics", "Laptop", "Laptop",
                        15000000, "Unknown", 0L, -1
                )
        );
    }
}
