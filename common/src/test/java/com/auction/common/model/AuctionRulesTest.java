package com.auction.common.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;
import java.util.List;
import java.util.Random;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

/** Behavioral, edge-case, lifecycle, and race-condition tests for {@link Auction}. */
class AuctionRulesTest {
  private final Instant now = Instant.parse("2026-11-03T12:00:00Z");

  private Auction auction() {
    Auction a =
        new Auction(
            new Art("Lot", "Description", 100L, "Artist"),
            "seller",
            now.minusSeconds(1),
            now.plusSeconds(5));
    a.changeStatus(AuctionStatus.RUNNING);
    return a;
  }

  @Test
  void firstBidMustExceedStartingPrice() {
    Auction a = auction();
    assertThrows(InvalidBidException.class, () -> a.placeBid("buyer", 100L, now));
    assertThrows(InvalidBidException.class, () -> a.placeBid("seller", 200L, now));
    assertThrows(InvalidBidException.class, () -> a.placeBid("", 200L, now));
    assertThrows(
        InvalidBidException.class, () -> a.placeBid("buyer", Auction.MAX_AMOUNT + 1, now));
    assertThrows(
        AuctionClosedException.class, () -> a.placeBid("buyer", 200L, a.getEndTime()));
    assertEquals(AuctionStatus.FINISHED, a.getStatus());

    Auction live =
        new Auction(
            new Art("Lot", "Description", 100L, "Artist"),
            "seller",
            Instant.now().minusSeconds(1),
            Instant.now().plusSeconds(60));
    live.start();
    assertThrows(
        InvalidBidException.class,
        () -> live.placeBid(new Bidder("buyer", "pw"), 150.5));
    assertThrows(
        InvalidBidException.class,
        () -> live.placeBid(new Bidder("buyer", "pw"), Double.POSITIVE_INFINITY));
  }

  @Test
  void stateMachineAndNoWinnerPayment() {
    Auction a = auction();
    assertThrows(AuctionException.class, () -> a.changeStatus(AuctionStatus.OPEN));
    a.changeStatus(AuctionStatus.FINISHED);
    assertThrows(AuctionException.class, () -> a.changeStatus(AuctionStatus.PAID));
    a.changeStatus(AuctionStatus.CANCELED);
    assertThrows(AuctionException.class, () -> a.changeStatus(AuctionStatus.RUNNING));
  }

  @Test
  void paymentAfterWinning() throws Exception {
    Auction a = auction();
    a.placeBid("buyer", 101L, now);
    a.changeStatus(AuctionStatus.FINISHED);
    a.changeStatus(AuctionStatus.PAID);
    assertThrows(AuctionException.class, () -> a.changeStatus(AuctionStatus.CANCELED));
  }

  @Test
  void bidAtMaximumAmountStillHasOneLeader() throws Exception {
    Auction a = auction();
    a.placeBid("first", Auction.MAX_AMOUNT, now);
    assertEquals(Auction.MAX_AMOUNT, a.getCurrentPrice());
    assertEquals("first", a.getLeaderId());
    assertThrows(
        InvalidBidException.class, () -> a.placeBid("second", Auction.MAX_AMOUNT, now));
  }

  @Test
  void observerFailureCannotFailBidAndHistoryImmutable() throws Exception {
    Auction a = auction();
    AtomicInteger seen = new AtomicInteger();
    a.addListener(
        (id, bid) -> {
          throw new IllegalStateException("slow observer");
        });
    BidListener listener = (id, bid) -> seen.incrementAndGet();
    a.addListener(listener);
    a.placeBid("buyer", 101L, now);
    assertEquals(1, seen.get());
    a.removeListener(listener);
    a.placeBid("buyer", 102L, now);
    assertEquals(1, seen.get());
    assertThrows(UnsupportedOperationException.class, () -> a.getHistory().clear());
  }

  @Test
  void invalidConstructionAndDraftUpdate() {
    assertThrows(IllegalArgumentException.class, () -> new Art("", "", 100L, "A"));
    assertThrows(IllegalArgumentException.class, () -> new Auction(null, "seller", now));

    Auction a =
        new Auction(
            new Vehicle("Vespa", "", 100L, 0L),
            "seller",
            now,
            now.plusSeconds(10));
    final long initialVersion = a.getVersion();

    a.update(
        new Electronics("Camera", "", 200L, 12),
        now.plusSeconds(3),
        now.plusSeconds(23));
    assertEquals(200L, a.getCurrentPrice());
    assertTrue(a.getItem() instanceof Electronics);
    assertTrue(a.getVersion() > initialVersion);

    // Starting a future-scheduled draft immediately shifts startTime to now while keeping duration.
    a.startNow(now.plusSeconds(1));
    assertEquals(AuctionStatus.RUNNING, a.getStatus());
    assertEquals(now.plusSeconds(21), a.getEndTime());

    assertThrows(
        AuctionException.class,
        () -> a.update(a.getItem(), now, now.plusSeconds(3)));
    assertThrows(AuctionException.class, () -> a.startNow(now));
  }

  @Test
  void draftRejectsIncompleteUpdateWithoutLosingItem() {
    Item original = new Art("Tranh", "", 100L, "A");
    Auction a = new Auction(original, "seller", now, now.plusSeconds(60));
    assertThrows(
        IllegalArgumentException.class,
        () -> a.update(null, now, now.plusSeconds(60)));
    assertEquals(original, a.getItem());
    assertEquals(100L, a.getCurrentPrice());
  }

  @Test
  void sequentialRandomManualBidsPreserveStrictOrderingForFixedSeeds() throws Exception {
    for (int seed = 0; seed < 20; seed++) {
      Auction a = auction();
      Random random = new Random(seed);
      for (int step = 0; step < 100; step++) {
        long before = a.getCurrentPrice();
        int historySize = a.getHistory().size();
        String bidder = "buyer" + random.nextInt(5);
        if (random.nextBoolean()) {
          long manual = before + 1L + random.nextInt(100);
          a.placeBid(bidder, manual, now);
          List<BidTransaction> history = a.getHistory();
          assertEquals(historySize + 1, history.size());
          assertEquals(manual, history.getLast().getAmount());
          assertEquals(manual, a.getCurrentPrice());
          assertEquals(bidder, a.getLeaderId());
        } else {
          assertThrows(InvalidBidException.class, () -> a.placeBid(bidder, before, now));
          assertEquals(before, a.getCurrentPrice());
        }
      }
    }
  }

  @Test
  void closingAndBidRaceHaveOneConsistentOutcome() throws Exception {
    try (var pool = Executors.newFixedThreadPool(2)) {
      for (int iteration = 0; iteration < 50; iteration++) {
        Auction a = auction();
        CountDownLatch go = new CountDownLatch(1);
        var bid =
            pool.submit(
                () -> {
                  go.await();
                  try {
                    a.placeBid("buyer", 200L, now);
                    return true;
                  } catch (AuctionClosedException expected) {
                    return false;
                  }
                });
        var close =
            pool.submit(
                () -> {
                  go.await();
                  a.changeStatus(AuctionStatus.FINISHED);
                  return true;
                });
        go.countDown();
        boolean accepted = bid.get(3, TimeUnit.SECONDS);
        close.get(3, TimeUnit.SECONDS);
        assertEquals(AuctionStatus.FINISHED, a.getStatus());
        assertEquals(accepted ? 1 : 0, a.getHistory().size());
        assertEquals(accepted ? 200L : 100L, a.getCurrentPrice());
        assertEquals(accepted ? "buyer" : null, a.getLeaderId());
        assertEquals(accepted ? "buyer" : null, a.getWinnerId());
      }
    }
  }

  @Test
  void rejectsNullArgumentsAndPreStartBids() {
    assertThrows(
        IllegalArgumentException.class,
        () -> new Auction(new Art("Lot", "Desc", 100L, "Artist"), "   ", now, now.plusSeconds(10)));

    Auction a = auction();
    assertThrows(IllegalArgumentException.class, () -> a.closeIfExpired(null));
    assertThrows(IllegalArgumentException.class, () -> a.placeBid((Bidder) null, 200.0));
    assertThrows(IllegalArgumentException.class, () -> a.placeBid("buyer", 200L, null));
    assertThrows(
        AuctionClosedException.class, () -> a.placeBid("buyer", 200L, now.minusSeconds(5)));

    Auction draft =
        new Auction(new Art("Lot", "Desc", 100L, "Artist"), "seller", now, now.plusSeconds(10));
    assertThrows(IllegalArgumentException.class, () -> draft.startNow(null));
  }

  @Test
  void twoArgPlaceBidAndLegacyPriceGettersWork() throws Exception {
    Instant realNow = Instant.now();
    Auction live =
        new Auction(
            new Art("Lot", "Desc", 100L, "Artist"),
            "seller",
            realNow.minusSeconds(1),
            realNow.plusSeconds(60));
    live.changeStatus(AuctionStatus.RUNNING);

    BidTransaction tx = live.placeBid("buyer1", 250L);
    assertEquals(100.0, live.getStartingPrice());
    assertEquals(250L, live.getCurrentPrice());
    assertEquals(250.0, tx.getPrice());
  }
}
