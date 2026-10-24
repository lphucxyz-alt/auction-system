package com.auction.common.model;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class AuctionManagerTest {

    @Test
    void getInstanceShouldReturnSameObject() {
        AuctionManager first = AuctionManager.getInstance();
        AuctionManager second = AuctionManager.getInstance();

        assertSame(first, second);
    }

    @Test
    void shouldAddAndFindItem() {
        AuctionManager manager = AuctionManager.getInstance();

        Item item = new Electronics(
                "Laptop", "Gaming laptop", 1000.0, 24);

        manager.addItem(item);

        assertSame(item, manager.findItem(item.getId()));

        manager.removeItem(item.getId());
    }
}
