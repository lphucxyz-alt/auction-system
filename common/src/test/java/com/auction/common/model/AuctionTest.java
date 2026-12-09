
package com.auction.common.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;

/**
 * Unit tests covering core Auction lifecycle, concurrency,
 * observers, and serialization.
 */
public class AuctionTest {

  private static class ConcreteItem extends Item {

    ConcreteItem(String name, String description, long startingPrice) {
      super(name, description, startingPrice);
    }

    @Override
    public void printInfo() {}
  }

  private Item item;
  private Bidder bidder1;

  @BeforeEach
  void setUp() {
    item = new ConcreteItem("Laptop Dell", "Core i7 16GB", 1000L);
    bidder1 = new Bidder("user1", "user1@gmail.com", "pass1");
  }

  private Auction newRunningAuction() {
    Item artItem =
            ItemFactory.createItem(
                    "art", "Tranh", "x", 1000L, "A", 0L, 0);

    Auction auction =
            new Auction(
                    artItem,
                    "seller",
                    Instant.now().plusSeconds(60));

    auction.changeStatus(AuctionStatus.RUNNING);

    return auction;
  }

  @Test
  @DisplayName("Đặt giá hợp lệ thành công")
  void testPlaceValidBid() throws Exception {
    Auction auction =
            new Auction(
                    item,
                    LocalDateTime.now(),
                    LocalDateTime.now().plusHours(1));

    auction.start();
    auction.placeBid(bidder1, 1200.0);

    assertEquals(1200.0, auction.getCurrentHighestPrice());
    assertEquals(bidder1, auction.getCurrentLeader());
    assertEquals(1, auction.getBidHistory().size());
  }

  @Test
  @DisplayName("Đặt giá thấp hơn hoặc bằng giá hiện tại ném InvalidBidException")
  void testPlaceBidLowerOrEqualThanCurrent() {
    Auction auction =
            new Auction(
                    item,
                    LocalDateTime.now(),
                    LocalDateTime.now().plusHours(1));

    auction.start();

    assertThrows(
            InvalidBidException.class,
            () -> auction.placeBid(bidder1, 900.0));

    assertThrows(
            InvalidBidException.class,
            () -> auction.placeBid(bidder1, 1000.0));
  }

  @Test
  @DisplayName("Đặt giá khi phiên chưa RUNNING ném AuctionClosedException")
  void testPlaceBidWhenNotRunning() {
    Auction auction =
            new Auction(
                    item,
                    LocalDateTime.now(),
                    LocalDateTime.now().plusHours(1));

    assertThrows(
            AuctionClosedException.class,
            () -> auction.placeBid(bidder1, 1500.0));
  }

  @Test
  @DisplayName("Chuyển trạng thái hợp lệ OPEN -> RUNNING -> FINISHED -> PAID")
  void testValidStatusTransitionsToPaid() throws Exception {
    Auction auction =
            new Auction(
                    item,
                    LocalDateTime.now(),
                    LocalDateTime.now().plusHours(1));

    assertEquals(AuctionStatus.OPEN, auction.getStatus());

    auction.start();
    assertEquals(AuctionStatus.RUNNING, auction.getStatus());

    auction.placeBid(bidder1, 1200.0);
    auction.finish();

    assertEquals(AuctionStatus.FINISHED, auction.getStatus());
    assertEquals(bidder1, auction.getWinner());

    auction.markPaid();

    assertEquals(AuctionStatus.PAID, auction.getStatus());
  }

  @Test
  @DisplayName("Chuyển trạng thái sai thứ tự và hủy phiên")
  void testInvalidStatusTransitionAndCancel() throws Exception {
    Auction auction =
            new Auction(
                    item,
                    LocalDateTime.now(),
                    LocalDateTime.now().plusHours(1));

    assertThrows(IllegalStateException.class, auction::markPaid);

    auction.start();

    assertThrows(IllegalStateException.class, auction::start);

    auction.placeBid(bidder1, 1200.0);
    auction.finish();
    auction.markPaid();

    assertThrows(IllegalStateException.class, auction::cancel);

    Auction noWinnerAuction =
            new Auction(
                    item,
                    LocalDateTime.now(),
                    LocalDateTime.now().plusHours(1));

    noWinnerAuction.start();
    noWinnerAuction.finish();

    assertThrows(
            AuctionException.class,
            noWinnerAuction::markPaid);

    Auction cancelable =
            new Auction(
                    item,
                    LocalDateTime.now(),
                    LocalDateTime.now().plusHours(1));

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
    auction.placeBid(bidder1, 1100.0);

    Thread.sleep(300);

    assertEquals(AuctionStatus.FINISHED, auction.getStatus());
    assertEquals(bidder1, auction.getWinner());

    assertThrows(
            AuctionClosedException.class,
            () -> auction.placeBid(bidder1, 1300.0));
  }

  @Test
  @DisplayName("Observer nhận đúng BidEvent kèm version tăng dần")
  void testObserverNotifiedWithNewBidEvent() throws Exception {
    Auction auction =
            new Auction(
                    item,
                    LocalDateTime.now(),
                    LocalDateTime.now().plusHours(1));

    auction.start();

    AtomicInteger notifiedCount = new AtomicInteger(0);

    auction.addObserver(
            event -> {
              int c = notifiedCount.incrementAndGet();

              assertEquals(auction, event.getAuction());
              assertEquals(bidder1, event.getBidder());
              assertEquals(c, event.getVersion());
            });

    auction.placeBid(bidder1, 1300.0);
    auction.placeBid(bidder1, 1400.0);

    assertEquals(2, notifiedCount.get());
  }

  @RepeatedTest(
          value = 100,
          name = "Kiểm thử đa luồng lần {currentRepetition}/100")
  @DisplayName("50 luồng đặt giá đồng thời không bị lost update")
  void testConcurrentBidding100Runs() throws InterruptedException {

    int threadCount = 50;

    Auction auction =
            new Auction(
                    item,
                    LocalDateTime.now(),
                    LocalDateTime.now().plusHours(1));

    auction.start();

    ExecutorService executor =
            Executors.newFixedThreadPool(threadCount);

    CountDownLatch startLatch = new CountDownLatch(1);
    CountDownLatch doneLatch = new CountDownLatch(threadCount);

    AtomicInteger successBids = new AtomicInteger(0);

    for (int i = 0; i < threadCount; i++) {
      final int index = i;

      executor.submit(
              () -> {
                try {
                  startLatch.await();

                  Bidder b =
                          new Bidder(
                                  "user" + index,
                                  "user" + index + "@gmail.com",
                                  "pass");

                  double bidAmount = 1000.0 + (index + 1) * 10.0;

                  auction.placeBid(b, bidAmount);

                  successBids.incrementAndGet();

                } catch (InvalidBidException
                         | AuctionClosedException ignored) {
                  // Losing a concurrent bid race is expected.
                } catch (InterruptedException e) {
                  Thread.currentThread().interrupt();
                } finally {
                  doneLatch.countDown();
                }
              });
    }

    startLatch.countDown();

    boolean completed =
            doneLatch.await(5, TimeUnit.SECONDS);

    executor.shutdown();

    assertTrue(completed, "Các luồng phải hoàn thành trong vòng 5 giây");
    assertTrue(successBids.get() >= 1, "Phải có ít nhất 1 bid thành công");

    List<BidTransaction> history = auction.getBidHistory();

    double lastPrice = 1000.0;

    for (BidTransaction tx : history) {
      assertTrue(
              tx.getAmount() > lastPrice,
              "Giá trong lịch sử phải tăng dần nghiêm ngặt");

      lastPrice = tx.getAmount();
    }

    assertEquals(1500.0, auction.getCurrentHighestPrice());
    assertEquals("user49", auction.getCurrentLeader().getUsername());

    assertEquals(
            history.get(history.size() - 1).getAmount(),
            auction.getCurrentHighestPrice());
  }

  @Test
  void rejectsLowerBid() throws Exception {
    Auction a = newRunningAuction();

    BidTransaction accepted =
            a.placeBid("b1", 2000L, Instant.now());

    assertEquals("b1", accepted.getBidderId());
    assertEquals(2000L, accepted.getAmount());

    assertThrows(
            InvalidBidException.class,
            () -> a.placeBid("b2", 2000L, Instant.now()));
  }

  @Test
  void rejectsBidWhenNotRunning() {
    Item artItem =
            ItemFactory.createItem(
                    "art", "Tranh", "x", 1000L, "A", 0L, 0);

    Auction a =
            new Auction(
                    artItem,
                    "seller",
                    Instant.now().plusSeconds(60));

    assertThrows(
            AuctionClosedException.class,
            () -> a.placeBid("b1", 5000L, Instant.now()));
  }

  @Test
  void notifiesListener() throws Exception {
    Auction a = newRunningAuction();

    AtomicInteger calls = new AtomicInteger();

    a.addListener((id, bid) -> calls.incrementAndGet());

    a.placeBid("b1", 2000L, Instant.now());

    assertEquals(1, calls.get());
  }

  @Test
  void concurrentBidsKeepConsistent() throws Exception {
    Auction a = newRunningAuction();

    int threads = 100;

    ExecutorService pool =
            Executors.newFixedThreadPool(threads);

    CountDownLatch ready = new CountDownLatch(threads);
    CountDownLatch go = new CountDownLatch(1);

    for (int i = 1; i <= threads; i++) {
      final int n = i;

      pool.submit(
              () -> {
                ready.countDown();

                try {
                  go.await();

                  a.placeBid(
                          "bidder" + n,
                          1000L + n * 100L,
                          Instant.now());

                } catch (InvalidBidException
                         | AuctionClosedException
                         | InterruptedException ignored) {
                  // Losing a concurrent bid race is expected.
                }
              });
    }

    ready.await();
    go.countDown();

    pool.shutdown();

    assertTrue(pool.awaitTermination(10, TimeUnit.SECONDS));

    assertEquals(1000L + threads * 100L, a.getCurrentPrice());
    assertEquals("bidder" + threads, a.getLeaderId());

    List<BidTransaction> bids = a.getHistory();

    for (int i = 1; i < bids.size(); i++) {
      assertTrue(
              bids.get(i).getAmount() > bids.get(i - 1).getAmount(),
              "Giá không được lùi");
    }

    assertEquals(a.getCurrentPrice(), bids.get(bids.size() - 1).getAmount());
  }

  @Test
  void deserializedAuctionRetainsLockAndCanContinueAcceptingBids()
          throws Exception {

    Auction original = newRunningAuction();

    original.placeBid("b1", 1500L, Instant.now());

    byte[] serialized;

    try (ByteArrayOutputStream buffer = new ByteArrayOutputStream();
         ObjectOutputStream out = new ObjectOutputStream(buffer)) {

      out.writeObject(original);
      serialized = buffer.toByteArray();
    }

    Auction restored;

    try (ObjectInputStream in =
                 new ObjectInputStream(
                         new ByteArrayInputStream(serialized))) {

      restored = (Auction) in.readObject();
    }

    assertEquals(1500L, restored.getCurrentPrice());
    assertEquals("b1", restored.getLeaderId());
    assertEquals(AuctionStatus.RUNNING, restored.getStatus());

    AtomicInteger listenerCalls = new AtomicInteger();
    AtomicInteger observerCalls = new AtomicInteger();

    restored.addListener((id, bid) -> listenerCalls.incrementAndGet());
    restored.addObserver(event -> observerCalls.incrementAndGet());

    restored.placeBid("b2", 2000L, Instant.now());

    assertEquals(2000L, restored.getCurrentPrice());
    assertEquals("b2", restored.getLeaderId());
    assertEquals(2, restored.getHistory().size());
    assertEquals(1, listenerCalls.get());
    assertEquals(1, observerCalls.get());
  }
}
