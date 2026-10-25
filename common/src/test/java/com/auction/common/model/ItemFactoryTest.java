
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
        assertEquals(15000000, item.getStartingPrice());
    }

    @Test
    void shouldCreateArt() {
        Item item = ItemFactory.createItem(
                "art", "Painting", "A painting", 2000000
        );

        assertInstanceOf(Art.class, item);
    }

    @Test
    void shouldCreateVehicle() {
        Item item = ItemFactory.createItem(
                "vehicle", "Car", "A car", 500000000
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
}

