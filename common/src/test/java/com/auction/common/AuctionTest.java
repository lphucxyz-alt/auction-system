package com.auction.common;

import com.auction.common.model.Auction;
import com.auction.common.model.AuctionClosedException;
import com.auction.common.model.BidTransaction;
import com.auction.common.model.InvalidBidException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.RepeatedTest;

import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.*;
        import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class ConcreteItem extends Item {
    public ConcreteItem(String name, String description, double startingPrice) {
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
        item = new ConcreteItem("Laptop Dell", "Core i7 16GB", 1000.0);
        bidder1 = new Bidder("user1", "user1@gmail.com", "pass1");
    }

    @Test
    @DisplayName("Đặt giá hợp lệ thành công")
    void testPlaceValidBid() throws Exception {
        Auction auction = new Auction(item, LocalDateTime.now(), LocalDateTime.now().plusHours(1));
        auction.start();

        auction.placeBid(bidder1, 1200.0);

        assertEquals(1200.0, auction.getCurrentHighestPrice());
        assertEquals(bidder1, auction.getCurrentLeader());
        assertEquals(1, auction.getBidHistory().size());
    }

    @Test
    @DisplayName("Đặt giá thấp hơn hoặc bằng giá hiện tại ném InvalidBidException")
    void testPlaceBidLowerOrEqualThanCurrent() {
        Auction auction = new Auction(item, LocalDateTime.now(), LocalDateTime.now().plusHours(1));
        auction.start();

        assertThrows(InvalidBidException.class, () -> auction.placeBid(bidder1, 900.0));
        assertThrows(InvalidBidException.class, () -> auction.placeBid(bidder1, 1000.0)); // Bằng giá khởi điểm
    }

    @Test
    @DisplayName("Đặt giá khi phiên chưa RUNNING ném AuctionClosedException")
    void testPlaceBidWhenNotRunning() {
        Auction auction = new Auction(item, LocalDateTime.now(), LocalDateTime.now().plusHours(1));
        // Chưa start() -> Trạng thái OPEN
        assertThrows(AuctionClosedException.class, () -> auction.placeBid(bidder1, 1500.0));
    }

    @Test
    @DisplayName("Chuyển trạng thái sai thứ tự ném IllegalStateException")
    void testInvalidStatusTransition() {
        Auction auction = new Auction(item, LocalDateTime.now(), LocalDateTime.now().plusHours(1));
        // Đang OPEN không thể sang PAID trực tiếp
        assertThrows(IllegalStateException.class, auction::markPaid);
    }

    @Test
    @DisplayName("Observer nhận đúng BidEvent (với previousPrice và auction) khi đặt giá")
    void testObserverNotifiedWithNewBidEvent() throws Exception {
        Auction auction = new Auction(item, LocalDateTime.now(), LocalDateTime.now().plusHours(1));
        auction.start();

        AtomicInteger notifiedCount = new AtomicInteger(0);
        auction.addObserver(event -> {
            notifiedCount.incrementAndGet();
            assertEquals(auction, event.getAuction());
            assertEquals(bidder1, event.getBidder());
            assertEquals(1300.0, event.getAmount());
            assertEquals(1000.0, event.getPreviousPrice()); // Giá trước đó là startingPrice
        });

        auction.placeBid(bidder1, 1300.0);
        assertEquals(1, notifiedCount.get());
    }

    @RepeatedTest(value = 100, name = "Kiểm thử đa luồng lần {currentRepetition}/100")
    @DisplayName("50 luồng đặt giá đồng thời không bị lost update hoặc lùi giá")
    void testConcurrentBidding100Runs() throws InterruptedException {
        int threadCount = 50;
        Auction auction = new Auction(item, LocalDateTime.now(), LocalDateTime.now().plusHours(1));
        auction.start();

        ExecutorService executor = Executors.newFixedThreadPool(threadCount);
        CountDownLatch startLatch = new CountDownLatch(1);
        CountDownLatch doneLatch = new CountDownLatch(threadCount);

        AtomicInteger successBids = new AtomicInteger(0);

        for (int i = 0; i < threadCount; i++) {
            final int index = i;
            executor.submit(() -> {
                try {
                    startLatch.await(); // Đợi tất cả luồng sẵn sàng
                    Bidder b = new Bidder("user" + index, "user" + index + "@gmail.com", "pass");
                    double bidAmount = 1000.0 + (index + 1) * 10.0;
                    auction.placeBid(b, bidAmount);
                    successBids.incrementAndGet();
                } catch (Exception ignored) {
                    // Lỗi kỳ vọng đối với các luồng bị chậm hơn giá hiện tại
                } finally {
                    doneLatch.countDown();
                }
            });
        }

        startLatch.countDown(); // Bắn tín hiệu chạy đồng thời
        boolean completed = doneLatch.await(5, TimeUnit.SECONDS);
        executor.shutdown();

        assertTrue(completed, "Các luồng phải hoàn thành trong vòng 5 giây");
        assertTrue(successBids.get() >= 1, "Phải có ít nhất 1 bid thành công");

        // Kiểm tra lịch sử giá tăng dần nghiêm ngặt (không lùi giá)
        List<BidTransaction> history = auction.getBidHistory();
        double lastPrice = 1000.0;
        for (BidTransaction tx : history) {
            assertTrue(tx.getAmount() > lastPrice, "Giá trong lịch sử phải tăng dần nghiêm ngặt");
            lastPrice = tx.getAmount();
        }

        // Giá hiện tại phải khớp chính xác với bản ghi bid cuối cùng trong lịch sử
        assertEquals(history.get(history.size() - 1).getAmount(), auction.getCurrentHighestPrice());
    }
}
