package com.auction.server;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.auction.common.model.Auction;
import com.auction.common.model.AuctionClosedException;
import com.auction.common.model.AuctionException;
import com.auction.common.model.AuctionStatus;
import com.auction.common.model.BidTransaction;
import com.auction.common.model.Electronics;
import com.auction.common.model.Item;
import java.time.Duration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/** Unit tests for Role B's standalone {@link AuctionService}. */
class ServiceTest {
  private final AuctionService service = new AuctionService();

  @AfterEach
  void tearDown() {
    service.shutdown();
  }

  @Test
  void createStartBidAndAutoCloseWorkEndToEnd() throws Exception {
    Item item = new Electronics("Tai nghe Sony", "Chống ồn", 4_000_000L, 12);
    Auction auction = service.create(item, "seller-1", Duration.ofMillis(250));
    assertSame(auction, service.find(auction.getId()));
    assertEquals(AuctionStatus.OPEN, auction.getStatus());

    service.start(auction);
    assertEquals(AuctionStatus.RUNNING, auction.getStatus());

    BidTransaction tx = service.placeBid(auction.getId(), "bidder-1", 4_500_000L);
    assertEquals(4_500_000L, tx.getAmount());
    assertEquals("bidder-1", auction.getLeaderId());

    long deadline = System.currentTimeMillis() + 3000;
    while (auction.getStatus() != AuctionStatus.FINISHED && System.currentTimeMillis() < deadline) {
      Thread.sleep(30);
    }
    assertEquals(AuctionStatus.FINISHED, auction.getStatus());
    assertEquals("bidder-1", auction.getWinnerId());

    assertThrows(
        AuctionClosedException.class,
        () -> service.placeBid(auction.getId(), "bidder-2", 5_000_000L));
  }

  @Test
  void rejectsInvalidDurationAndMissingAuction() {
    Item item = new Electronics("Loa JBL", "Mới", 2_000_000L, 6);
    assertThrows(
        IllegalArgumentException.class, () -> service.create(item, "seller-1", Duration.ZERO));
    assertThrows(
        AuctionException.class, () -> service.placeBid("missing-id", "bidder-1", 3_000_000L));
    assertTrue(service.find(null) == null);
  }
}
