
package com.auction.common.model;

import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class AuctionObserverTest {

    private Auction createRunningAuction() {
        return new Auction(
                new Electronics("Laptop", "Test laptop", 100.0, 12),
                LocalDateTime.now().minusMinutes(1),
                LocalDateTime.now().plusMinutes(10));
    }

    private Bidder createBidder(String username) {
        return new Bidder(username, username + "@example.com", "password");
    }

    @Test
    void shouldNotifyObserverAfterSuccessfulBid() {
        Auction auction = createRunningAuction();
        List<BidEvent> receivedEvents = new ArrayList<>();
        auction.addObserver(receivedEvents::add);

        Bidder bidder = createBidder("alice");
        auction.placeBid(bidder, 150.0);

        assertEquals(1, receivedEvents.size());
        BidEvent event = receivedEvents.get(0);
        assertSame(auction, event.getAuction());
        assertSame(bidder, event.getBidder());
        assertEquals(150.0, event.getAmount());
        assertEquals(100.0, event.getPreviousPrice());
        assertNotNull(event.getTimestamp());
    }

    @Test
    void shouldNotNotifyObserverWhenBidIsInvalid() {
        Auction auction = createRunningAuction();
        AtomicInteger notificationCount = new AtomicInteger();
        auction.addObserver(event -> notificationCount.incrementAndGet());

        assertThrows(
                IllegalArgumentException.class,
                () -> auction.placeBid(createBidder("alice"), 90.0));

        assertEquals(0, notificationCount.get());
        assertEquals(100.0, auction.getCurrentPrice());
    }

    @Test
    void shouldStopNotifyingAfterObserverIsRemoved() {
        Auction auction = createRunningAuction();
        AtomicInteger notificationCount = new AtomicInteger();
        AuctionObserver observer =
                event -> notificationCount.incrementAndGet();

        auction.addObserver(observer);
        auction.removeObserver(observer);
        auction.placeBid(createBidder("alice"), 150.0);

        assertEquals(0, notificationCount.get());
    }

    @Test
    void shouldNotifyEveryRegisteredObserver() {
        Auction auction = createRunningAuction();
        AtomicInteger firstCount = new AtomicInteger();
        AtomicInteger secondCount = new AtomicInteger();

        auction.addObserver(event -> firstCount.incrementAndGet());
        auction.addObserver(event -> secondCount.incrementAndGet());

        auction.placeBid(createBidder("alice"), 150.0);

        assertEquals(1, firstCount.get());
        assertEquals(1, secondCount.get());
    }

    @Test
    void concurrentBidsShouldNotLoseTheHighestPrice()
            throws InterruptedException {

        Auction auction = createRunningAuction();
        int bidderCount = 20;
        CountDownLatch ready = new CountDownLatch(bidderCount);
        CountDownLatch start = new CountDownLatch(1);
        AtomicInteger successfulBids = new AtomicInteger();
        AtomicInteger notifications = new AtomicInteger();

        auction.addObserver(event -> notifications.incrementAndGet());

        List<Thread> threads = new ArrayList<>();

        for (int i = 1; i <= bidderCount; i++) {
            final int bidAmount = 100 + i;

            Thread thread = new Thread(() -> {
                ready.countDown();

                try {
                    start.await();
                    auction.placeBid(
                            createBidder("bidder" + bidAmount), bidAmount);
                    successfulBids.incrementAndGet();

                } catch (IllegalArgumentException
                         | IllegalStateException ignored) {
                    // A lower bid may become invalid if a higher bid wins first.
                } catch (InterruptedException exception) {
                    Thread.currentThread().interrupt();
                }
            });

            threads.add(thread);
            thread.start();
        }

        ready.await();
        start.countDown();

        for (Thread thread : threads) {
            thread.join();
        }

        assertEquals(120.0, auction.getCurrentPrice());
        assertTrue(successfulBids.get() >= 1);
        assertEquals(successfulBids.get(), notifications.get());
    }

    @Test
    void shouldNotStopOtherObserversWhenOneObserverFails() {
        Auction auction = createRunningAuction();
        AtomicInteger laterObserverCount = new AtomicInteger();

        auction.addObserver(event -> {
            throw new IllegalStateException("Observer failure");
        });

        auction.addObserver(
                event -> laterObserverCount.incrementAndGet());

        assertDoesNotThrow(
                () -> auction.placeBid(createBidder("alice"), 150.0));

        assertEquals(1, laterObserverCount.get());
        assertEquals(150.0, auction.getCurrentPrice());
    }
}

