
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
        Auction auction = new Auction(
                new Electronics("Laptop", "Test laptop", 100L, 12),
                LocalDateTime.now().minusMinutes(1),
                LocalDateTime.now().plusMinutes(10));
        auction.start();
        return auction;
    }

    private Bidder createBidder(String u) {
        return new Bidder(u, u + "@example.com", "password");
    }

    @Test
    void shouldNotifyObserverAfterSuccessfulBid() throws Exception {
        Auction auction = createRunningAuction();
        List<BidEvent> events = new ArrayList<>();
        auction.addObserver(events::add);

        Bidder bidder = createBidder("alice");
        auction.placeBid(bidder, 150L);

        assertEquals(1, events.size());
        assertSame(auction, events.get(0).getAuction());
        assertSame(bidder, events.get(0).getBidder());
        assertEquals(150L, events.get(0).getAmount());
        assertEquals(100L, events.get(0).getPreviousPrice());
        assertNotNull(events.get(0).getTimestamp());
    }

    @Test
    void shouldNotNotifyObserverWhenBidIsInvalid() {
        Auction auction = createRunningAuction();
        AtomicInteger count = new AtomicInteger();

        auction.addObserver(e -> count.incrementAndGet());

        assertThrows(InvalidBidException.class,
                () -> auction.placeBid(createBidder("alice"), 90L));

        assertEquals(0, count.get());
        assertEquals(100L, auction.getCurrentHighestPrice());
    }

    @Test
    void shouldStopNotifyingAfterObserverIsRemoved() throws Exception {
        Auction auction = createRunningAuction();
        AtomicInteger count = new AtomicInteger();

        AuctionObserver obs = e -> count.incrementAndGet();

        auction.addObserver(obs);
        auction.removeObserver(obs);
        auction.placeBid(createBidder("alice"), 150L);

        assertEquals(0, count.get());
    }

    @Test
    void shouldNotifyEveryRegisteredObserver() throws Exception {
        Auction auction = createRunningAuction();
        AtomicInteger c1 = new AtomicInteger(), c2 = new AtomicInteger();

        auction.addObserver(e -> c1.incrementAndGet());
        auction.addObserver(e -> c2.incrementAndGet());

        auction.placeBid(createBidder("alice"), 150L);

        assertEquals(1, c1.get());
        assertEquals(1, c2.get());
    }

    @Test
    void concurrentBidsShouldNotLoseTheHighestPrice()
            throws InterruptedException {

        Auction auction = createRunningAuction();
        int n = 20;

        CountDownLatch ready = new CountDownLatch(n);
        CountDownLatch start = new CountDownLatch(1);

        AtomicInteger ok = new AtomicInteger();
        AtomicInteger notif = new AtomicInteger();

        auction.addObserver(e -> notif.incrementAndGet());

        List<Thread> threads = new ArrayList<>();

        for (int i = 1; i <= n; i++) {
            final long amt = 100L + i;

            Thread t = new Thread(() -> {
                ready.countDown();

                try {
                    start.await();
                    auction.placeBid(
                            createBidder("b" + amt), amt);
                    ok.incrementAndGet();

                } catch (InvalidBidException |
                         AuctionClosedException ignored) {

                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            });

            threads.add(t);
            t.start();
        }

        ready.await();
        start.countDown();

        for (Thread t : threads) {
            t.join();
        }

        assertEquals(120L, auction.getCurrentHighestPrice());
        assertTrue(ok.get() >= 1);
        assertEquals(ok.get(), notif.get());
    }

    @Test
    void shouldNotStopOtherObserversWhenOneObserverFails() {
        Auction auction = createRunningAuction();
        AtomicInteger count = new AtomicInteger();

        auction.addObserver(e -> {
            throw new IllegalStateException("fail");
        });

        auction.addObserver(e -> count.incrementAndGet());

        assertDoesNotThrow(
                () -> auction.placeBid(createBidder("alice"), 150L));

        assertEquals(1, count.get());
        assertEquals(150L, auction.getCurrentHighestPrice());
    }
}
