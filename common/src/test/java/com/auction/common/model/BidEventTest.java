package com.auction.common.model;

import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

class BidEventTest {

    @Test
    void constructorStoresAllFieldsIncludingVersion() {
        Item item = new Electronics("Laptop", "Gaming laptop", 1000, 12);
        LocalDateTime start = LocalDateTime.now().minusMinutes(1);
        LocalDateTime end = LocalDateTime.now().plusMinutes(10);
        Auction auction = new Auction(item, start, end);
        Bidder bidder = new Bidder("buyer", "buyer@example.com", "password");
        LocalDateTime timestamp = LocalDateTime.now();

        BidEvent event = new BidEvent(
                auction, bidder, 1200, 1000, timestamp, 7L);

        assertSame(auction, event.getAuction());
        assertSame(bidder, event.getBidder());
        assertEquals(1200, event.getAmount());
        assertEquals(1000, event.getPreviousPrice());
        assertEquals(timestamp, event.getTimestamp());
        assertEquals(7L, event.getVersion());
    }

    @Test
    void legacyConstructorDefaultsVersionToZero() {
        Item item = new Electronics("Laptop", "Gaming laptop", 1000, 12);
        Auction auction = new Auction(
                item,
                LocalDateTime.now().minusMinutes(1),
                LocalDateTime.now().plusMinutes(10));
        Bidder bidder = new Bidder("buyer", "buyer@example.com", "password");

        BidEvent event = new BidEvent(
                auction, bidder, 1200, 1000, LocalDateTime.now());

        assertEquals(0L, event.getVersion());
    }

    @Test
    void constructorRejectsNullReferences() {
        Item item = new Electronics("Laptop", "Gaming laptop", 1000, 12);
        Auction auction = new Auction(
                item,
                LocalDateTime.now().minusMinutes(1),
                LocalDateTime.now().plusMinutes(10));
        Bidder bidder = new Bidder("buyer", "buyer@example.com", "password");
        LocalDateTime now = LocalDateTime.now();

        assertThrows(IllegalArgumentException.class,
                () -> new BidEvent(null, bidder, 1200, 1000, now, 1));
        assertThrows(IllegalArgumentException.class,
                () -> new BidEvent(auction, null, 1200, 1000, now, 1));
        assertThrows(IllegalArgumentException.class,
                () -> new BidEvent(auction, bidder, 1200, 1000, null, 1));
    }

    @Test
    void constructorRejectsNonFinitePrices() {
        Item item = new Electronics("Laptop", "Gaming laptop", 1000, 12);
        Auction auction = new Auction(
                item,
                LocalDateTime.now().minusMinutes(1),
                LocalDateTime.now().plusMinutes(10));
        Bidder bidder = new Bidder("buyer", "buyer@example.com", "password");
        LocalDateTime now = LocalDateTime.now();

        assertThrows(IllegalArgumentException.class,
                () -> new BidEvent(auction, bidder,
                        Double.NaN, 1000, now, 1));
        assertThrows(IllegalArgumentException.class,
                () -> new BidEvent(auction, bidder,
                        1200, Double.POSITIVE_INFINITY, now, 1));
    }
}
