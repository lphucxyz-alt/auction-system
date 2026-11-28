package com.auction.common.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

/**
 * Behavioral, edge-case, auto-bidding, anti-sniping, and race-condition tests for {@link Auction}
 * ported and adapted from the secondary reference repository.
 */
class AuctionRulesTest {
  private final Instant now = Instant.parse("2026-11-03T12:00:00Z");

  private Auction auction(boolean antiSniping) {
    Auction a =
        new Auction(
            new Art("Lot", "Description", 100.0, "Artist"),
            "seller",
            now.minusSeconds(1),
            now.plusSeconds(5),
            antiSniping);
    a.changeStatus(AuctionStatus.RUNNING);
    return a;
  }

  @Test
  void firstBidMustExceedStartingPrice() {
    Auction a = auction(false);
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
            new Art("Lot", "Description", 100.0, "Artist"),
            "seller",
            Instant.now().minusSeconds(1),
            Instant.now().plusSeconds(60),
            false);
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
    Auction a = auction(false);
    assertThrows(AuctionException.class, () -> a.changeStatus(AuctionStatus.OPEN));
    a.changeStatus(AuctionStatus.FINISHED);
    assertThrows(AuctionException.class, () -> a.changeStatus(AuctionStatus.PAID));
    a.changeStatus(AuctionStatus.CANCELED);
    assertThrows(AuctionException.class, () -> a.changeStatus(AuctionStatus.RUNNING));
  }

  @Test
  void paymentAfterWinning() throws Exception {
    Auction a = auction(false);
    a.placeBid("buyer", 101L, now);
    a.changeStatus(AuctionStatus.FINISHED);
    a.changeStatus(AuctionStatus.PAID);
    assertThrows(AuctionException.class, () -> a.changeStatus(AuctionStatus.CANCELED));
  }

  @Test
  void automaticCapsAndTiePriority() throws Exception {
    Auction a = auction(false);
    a.configureAutoBid("early", 500L, 10L, now);
    assertEquals(110L, a.getCurrentPrice());
    a.configureAutoBid("late", 500L, 10L, now);
    assertEquals("early", a.getLeaderId());
    assertEquals(500L, a.getCurrentPrice());
    assertTrue(a.getHistory().stream().allMatch(b -> b.getAmount() <= 500L));

    // Updating an existing auto-bid keeps its earlier registration priority over newer rivals.
    a.configureAutoBid("early", 700L, 10L, now);
    a.configureAutoBid("late", 700L, 10L, now);
    assertEquals("early", a.getLeaderId());
    assertEquals(700L, a.getCurrentPrice());
  }

  @Test
  void proxyNeverExceedsCapAndManualBidCanWin() throws Exception {
    Auction a = auction(false);
    List<BidEvent> events = new ArrayList<>();
    a.addObserver(events::add);

    a.configureAutoBid("auto", 300L, 10L, now);
    a.placeBid("manual", 200L, now);
    assertEquals("auto", a.getLeaderId());
    assertEquals(210L, a.getCurrentPrice());
    assertEquals(200.0, events.getLast().getPreviousPrice());
    assertEquals(210.0, events.getLast().getAmount());

    a.placeBid("manual", 301L, now);
    assertEquals("manual", a.getLeaderId());
    assertEquals(301L, a.getCurrentPrice());

    a.configureAutoBid("other", 1000L, Auction.MAX_AMOUNT, now);
    assertEquals(1000L, a.getCurrentPrice());
    assertThrows(InvalidBidException.class, () -> a.configureAutoBid("bad", 999L, 1L, now));
    assertThrows(InvalidBidException.class, () -> a.configureAutoBid("bad", 2000L, 0L, now));
    assertThrows(
        InvalidBidException.class,
        () -> a.configureAutoBid("bad", 2000L, Auction.MAX_AMOUNT + 1, now));
  }

  @Test
  void removeAutoBidStopsResponses() throws Exception {
    Auction a = auction(false);
    long beforeVersion = a.getVersion();
    a.configureAutoBid("auto", 1000L, 10L, now);
    assertTrue(a.getVersion() > beforeVersion);
    long afterAutoVersion = a.getVersion();

    a.removeAutoBid("auto");
    assertTrue(a.getVersion() > afterAutoVersion);

    a.placeBid("manual", 500L, now);
    assertEquals("manual", a.getLeaderId());
    assertEquals(500L, a.getCurrentPrice());
  }

  @Test
  void antiSnipingOnlyChangesLastSeconds() throws Exception {
    Auction a = auction(true);
    a.placeBid("buyer", 101L, now);
    assertEquals(now.plusSeconds(30), a.getEndTime());
    a.placeBid("buyer", 102L, now.plusSeconds(1));
    assertEquals(now.plusSeconds(30), a.getEndTime());
    a.placeBid("buyer", 103L, now.plusSeconds(25));
    assertEquals(now.plusSeconds(55), a.getEndTime());

    Auction disabled = auction(false);
    disabled.placeBid("buyer", 101L, now);
    assertEquals(now.plusSeconds(5), disabled.getEndTime());
  }

  @Test
  void antiSnipingReschedulesAutoCloseWithoutClosingEarly() throws Exception {
    Instant realNow = Instant.now();
    Auction a =
        new Auction(
            new Art("Lot", "Description", 100.0, "Artist"),
            "seller",
            realNow.minusSeconds(1),
            realNow.plusMillis(200),
            true);
    a.start();
    a.placeBid("buyer", 150L, Instant.now());

    // Wait past the original 200ms deadline; anti-sniping extended endTime by ~30s.
    Thread.sleep(350);
    assertEquals(AuctionStatus.RUNNING, a.getStatus());
  }

  @Test
  void observerFailureCannotFailBidAndHistoryImmutable() throws Exception {
    Auction a = auction(false);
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
    assertThrows(IllegalArgumentException.class, () -> new Art("", "", 100.0, "A"));
    assertThrows(IllegalArgumentException.class, () -> new Auction(null, "seller", now));

    Auction a =
        new Auction(
            new Vehicle("Vespa", "", 100.0, 0L),
            "seller",
            now,
            now.plusSeconds(10),
            true);
    final long initialVersion = a.getVersion();

    a.update(
        new Electronics("Camera", "", 200.0, 12),
        now.plusSeconds(3),
        now.plusSeconds(23),
        false);
    assertEquals(200L, a.getCurrentPrice());
    assertTrue(a.getItem() instanceof Electronics);
    assertTrue(a.getVersion() > initialVersion);

    // Starting a future-scheduled draft immediately shifts startTime to now while keeping duration.
    a.startNow(now.plusSeconds(1));
    assertEquals(AuctionStatus.RUNNING, a.getStatus());
    assertEquals(now.plusSeconds(21), a.getEndTime());

    assertThrows(
        AuctionException.class,
        () -> a.update(a.getItem(), now, now.plusSeconds(3), false));
    assertThrows(AuctionException.class, () -> a.startNow(now));
  }

  @Test
  void autoBidAtMaximumAmountStillHasOneLeader() throws Exception {
    Auction a = auction(false);
    a.configureAutoBid("first", Auction.MAX_AMOUNT, Auction.MAX_AMOUNT, now);
    assertEquals(Auction.MAX_AMOUNT, a.getCurrentPrice());
    assertEquals("first", a.getLeaderId());
    assertThrows(
        InvalidBidException.class, () -> a.placeBid("second", Auction.MAX_AMOUNT, now));
  }

  @Test
  void draftRejectsIncompleteUpdateWithoutLosingItem() {
    Item original = new Art("Tranh", "", 100.0, "A");
    Auction a = new Auction(original, "seller", now, now.plusSeconds(60), false);
    assertThrows(
        IllegalArgumentException.class,
        () -> a.update(null, now, now.plusSeconds(60), false));
    assertEquals(original, a.getItem());
    assertEquals(100L, a.getCurrentPrice());
  }

  @Test
  void mixedBidsAndRuleChangesPreservePriceAndCapsForFixedSeeds() throws Exception {
    for (int seed = 0; seed < 20; seed++) {
      Auction a = auction(false);
      Random random = new Random(seed);
      Map<String, Long> caps = new HashMap<>();
      for (int step = 0; step < 200; step++) {
        long before = a.getCurrentPrice();
        int historySize = a.getHistory().size();
        String bidder = "buyer" + random.nextInt(5);
        int operation = random.nextInt(4);
        long manual = before + 1L + random.nextInt(100);
        switch (operation) {
          case 0 -> a.placeBid(bidder, manual, now);
          case 1 -> {
            long cap = before + 1L + random.nextInt(5000);
            caps.put(bidder, cap);
            a.configureAutoBid(bidder, cap, 1L + random.nextInt(100), now);
          }
          case 2 -> {
            caps.remove(bidder);
            a.removeAutoBid(bidder);
          }
          default -> assertThrows(InvalidBidException.class, () -> a.placeBid(bidder, before, now));
        }
        List<BidTransaction> history = a.getHistory();
        long previous = before;
        for (int i = historySize; i < history.size(); i++) {
          BidTransaction bid = history.get(i);
          assertTrue(bid.getAmount() > previous, "seed=" + seed + " step=" + step);
          if (!(operation == 0 && i == historySize)) {
            assertTrue(caps.containsKey(bid.getBidderId()));
            assertTrue(bid.getAmount() <= caps.get(bid.getBidderId()));
          }
          previous = bid.getAmount();
        }
        assertEquals(previous, a.getCurrentPrice());
        if (!history.isEmpty()) {
          assertEquals(history.getLast().getBidderId(), a.getLeaderId());
        }
      }
    }
  }

  @Test
  void closingAndBidRaceHaveOneConsistentOutcome() throws Exception {
    try (var pool = Executors.newFixedThreadPool(2)) {
      for (int iteration = 0; iteration < 50; iteration++) {
        Auction a = auction(false);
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
}
