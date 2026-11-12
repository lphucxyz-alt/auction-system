
package com.auction.common.model;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class ConcreteItem extends Item {
    public ConcreteItem(String name, String description, long startingPrice) {
        super(name, description, startingPrice);
    }

    @Override
    public void printInfo() {}
}

public class AuctionTest {
    private Item item;
    private Bidder bidder1;

    @BeforeEach
    void setUp() {
        item = new ConcreteItem("Laptop Dell", "Core i7 16GB", 1000L);
        bidder1 = new Bidder("user1", "user1@gmail.com", "pass1");
    }

    @Test
    @DisplayName("Đặt giá hợp lệ thành công")
    void testPlaceValidBid() throws Exception {
        Auction auction = new Auction(
                item, LocalDateTime.now(), LocalDateTime.now().plusHours(1));
        auction.start();
        auction.placeBid(bidder1, 1200L);

        assertEquals(1200L, auction.getCurrentHighestPrice());
        assertEquals(bidder1, auction.getCurrentLeader());
        assertEquals(1, auction.getBidHistory().size());
    }

    @Test
    @DisplayName("Đặt giá thấp hơn hoặc bằng giá hiện tại ném InvalidBidException")
    void testPlaceBidLowerOrEqualThanCurrent() {
        Auction auction = new Auction(
                item, LocalDateTime.now(), LocalDateTime.now().plusHours(1));
        auction.start();

        assertThrows(InvalidBidException.class,
                () -> auction.placeBid(bidder1, 900L));
        assertThrows(InvalidBidException.class,
                () -> auction.placeBid(bidder1, 1000L));
    }

    @Test
    @DisplayName("Đặt giá khi phiên chưa RUNNING ném AuctionClosedException")
    void testPlaceBidWhenNotRunning() {
        Auction auction = new Auction(
                item, LocalDateTime.now(), LocalDateTime.now().plusHours(1));

        assertThrows(AuctionClosedException.class,
                () -> auction.placeBid(bidder1, 1500L));
    }

    @Test
    @DisplayName("Chuyển trạng thái hợp lệ OPEN -> RUNNING -> FINISHED -> PAID")
    void testValidStatusTransitionsToPaid() throws Exception {
        Auction auction = new Auction(
                item, LocalDateTime.now(), LocalDateTime.now().plusHours(1));

        assertEquals(AuctionStatus.OPEN, auction.getStatus());

        auction.start();
        assertEquals(AuctionStatus.RUNNING, auction.getStatus());

        auction.placeBid(bidder1, 1200L);
        auction.finish();
        assertEquals(AuctionStatus.FINISHED, auction.getStatus());
        assertEquals(bidder1, auction.getWinner());

        auction.markPaid();
        assertEquals(AuctionStatus.PAID, auction.getStatus());
    }

    @Test
    @DisplayName("Chuyển trạng thái sai thứ tự và hủy phiên")
    void testInvalidStatusTransitionAndCancel() {
        Auction auction = new Auction(
                item, LocalDateTime.now(), LocalDateTime.now().plusHours(1));

        assertThrows(IllegalStateException.class, auction::markPaid);

        auction.start();
        assertThrows(IllegalStateException.class, auction::start);

        auction.finish();
        auction.markPaid();
        assertThrows(IllegalStateException.class, auction::cancel);

        Auction cancelable = new Auction(
                item, LocalDateTime.now(), LocalDateTime.now().plusHours(1));
        cancelable.cancel();

        assertEquals(AuctionStatus.CANCELED, cancelable.getStatus());
    }

    @Test
    @DisplayName("Tự động đóng phiên khi hết giờ và từ chối bid sau endTime")
    void testAutoCloseOnExpirationAndRejectLateBid() throws Exception {
        LocalDateTime start = LocalDateTime.now().minusSeconds(1);
        LocalDateTime end = LocalDateTime.now().plusNanos(150_000_000L);

        Auction auction = new Auction(item, start, end);
        auction.start();
        auction.placeBid(bidder1, 1100L);

        Thread.sleep(300);

        assertEquals(AuctionStatus.FINISHED, auction.getStatus());
        assertEquals(bidder1, auction.getWinner());
        assertThrows(AuctionClosedException.class,
                () -> auction.placeBid(bidder1, 1300L));
    }

    @Test
    @DisplayName("Observer nhận đúng BidEvent kèm version tăng dần")
    void testObserverNotifiedWithNewBidEvent() throws Exception {
        Auction auction = new Auction(
                item, LocalDateTime.now(), LocalDateTime.now().plusHours(1));
        auction.start();

        AtomicInteger notifiedCount = new AtomicInteger(0);

        auction.addObserver(event -> {
            int c = notifiedCount.incrementAndGet();
            assertEquals(auction, event.getAuction());
            assertEquals(bidder1, event.getBidder());
            assertEquals(c, event.getVersion());
        });

        auction.placeBid(bidder1, 1300L);
        auction.placeBid(bidder1, 1400L);

        assertEquals(2, notifiedCount.get());
    }

    @RepeatedTest(value = 100, name = "Kiểm thử đa luồng lần {currentRepetition}/100")
    @DisplayName("50 luồng đặt giá đồng thời không bị lost update, giá cuối luôn là 1500")
    void testConcurrentBidding100Runs() throws InterruptedException {
        int threadCount = 50;

        Auction auction = new Auction(
                item, LocalDateTime.now(), LocalDateTime.now().plusHours(1));
        auction.start();

        ExecutorService executor = Executors.newFixedThreadPool(threadCount);
        CountDownLatch startLatch = new CountDownLatch(1);
        CountDownLatch doneLatch = new CountDownLatch(threadCount);
        AtomicInteger successBids = new AtomicInteger(0);

        for (int i = 0; i < threadCount; i++) {
            final int index = i;

            executor.submit(() -> {
                try {
                    startLatch.await();

                    Bidder b = new Bidder(
                            "user" + index,
                            "user" + index + "@gmail.com",
                            "pass"
                    );

                    long bidAmount = 1000L + (index + 1) * 10L;
                    auction.placeBid(b, bidAmount);
                    successBids.incrementAndGet();

                } catch (InvalidBidException | AuctionClosedException ignored) {
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                } finally {
                    doneLatch.countDown();
                }
            });
        }

        startLatch.countDown();
        boolean completed = doneLatch.await(5, TimeUnit.SECONDS);
        executor.shutdown();

        assertTrue(completed, "Các luồng phải hoàn thành trong vòng 5 giây");
        assertTrue(successBids.get() >= 1, "Phải có ít nhất 1 bid thành công");

        List<BidTransaction> history = auction.getBidHistory();
        long lastPrice = 1000L;

        for (BidTransaction tx : history) {
            assertTrue(
                    tx.getAmount() > lastPrice,
                    "Giá trong lịch sử phải tăng dần nghiêm ngặt"
            );
            lastPrice = tx.getAmount();
        }

        assertEquals(1500L, auction.getCurrentHighestPrice());
        assertEquals("user49", auction.getCurrentLeader().getUsername());
        assertEquals(
                history.get(history.size() - 1).getAmount(),
                auction.getCurrentHighestPrice()
        );
    }
}
