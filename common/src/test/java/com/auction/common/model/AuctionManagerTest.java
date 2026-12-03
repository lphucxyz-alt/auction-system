package com.auction.common.model;

import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

class AuctionManagerTest {

    private final AuctionManager manager = AuctionManager.getInstance();

    @Test
    void getInstanceShouldReturnSameObject() {
        assertSame(AuctionManager.getInstance(), AuctionManager.getInstance());
    }

    @Test
    void shouldAddFindAndRemoveItem() {
        Item item = new Electronics("Laptop", "Gaming laptop", 1000, 24);

        manager.addItem(item);
        assertSame(item, manager.findItem(item.getId()));
        assertTrue(manager.removeItem(item.getId()));
        assertNull(manager.findItem(item.getId()));
        assertFalse(manager.removeItem(item.getId()));
    }

    @Test
    void shouldRejectNullAndDuplicateItems() {
        assertThrows(IllegalArgumentException.class,
                () -> manager.addItem(null));

        Item item = new Electronics("Phone", "Smartphone", 500, 12);
        manager.addItem(item);
        try {
            assertThrows(IllegalArgumentException.class,
                    () -> manager.addItem(item));
        } finally {
            manager.removeItem(item.getId());
        }
    }

    @Test
    void findAndRemoveShouldHandleNullIds() {
        assertNull(manager.findItem(null));
        assertFalse(manager.removeItem(null));
        assertNull(manager.findAuction(null));
        assertFalse(manager.removeAuction(null));
    }

    @Test
    void getAllItemsShouldReturnUnmodifiableCollection() {
        Item item = new Electronics("Tablet", "Android tablet", 700, 12);
        manager.addItem(item);
        try {
            assertTrue(manager.getAllItems().contains(item));
            assertThrows(UnsupportedOperationException.class,
                    () -> manager.getAllItems().clear());
        } finally {
            manager.removeItem(item.getId());
        }
    }

    @Test
    void shouldCreateFindAndRemoveAuction() {
        Item item = new Electronics("Camera", "Digital camera", 2000, 12);
        LocalDateTime start = LocalDateTime.now().plusMinutes(1);
        LocalDateTime end = start.plusHours(1);

        Auction auction = manager.createAuction(item, start, end);
        try {
            assertSame(auction, manager.findAuction(auction.getId()));
            assertSame(item, manager.findItem(item.getId()));
            assertTrue(manager.getAllAuctions().contains(auction));
            assertTrue(manager.removeAuction(auction.getId()));
            assertNull(manager.findAuction(auction.getId()));
        } finally {
            manager.removeAuction(auction.getId());
            manager.removeItem(item.getId());
        }
    }

    @Test
    void createAuctionShouldRejectInvalidArguments() {
        LocalDateTime start = LocalDateTime.now();
        LocalDateTime end = start.plusHours(1);

        assertThrows(IllegalArgumentException.class,
                () -> manager.createAuction(null, start, end));

        Item item = new Electronics("Watch", "Smart watch", 900, 12);
        assertThrows(IllegalArgumentException.class,
                () -> manager.createAuction(item, end, start));
    }
}
