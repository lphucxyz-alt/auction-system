package com.auction.server;

import com.auction.common.model.Auction;
import com.auction.common.model.AuctionClosedException;
import com.auction.common.model.AuctionException;
import com.auction.common.model.AuctionStatus;
import com.auction.common.model.BidTransaction;
import com.auction.common.model.InvalidBidException;
import com.auction.common.model.Item;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/** Standalone in-memory auction domain service for isolated bidding and auto-close tests. */
public class AuctionService {
  private final Map<String, Auction> auctions = new ConcurrentHashMap<>();
  private final ScheduledExecutorService scheduler =
      Executors.newScheduledThreadPool(
          2,
          task -> {
            Thread thread = new Thread(task, "auction-service-clock");
            thread.setDaemon(true);
            return thread;
          });

  /** Creates and registers an {@code OPEN} auction with the given duration. */
  public Auction create(Item item, String sellerId, Duration length) {
    if (length == null || length.isNegative() || length.isZero()) {
      throw new IllegalArgumentException("Thời lượng phiên phải lớn hơn 0");
    }
    Instant now = Instant.now();
    Auction auction = new Auction(item, sellerId, now, now.plus(length), false);
    auction.setServerManagedClock(true);
    auctions.put(auction.getId(), auction);
    return auction;
  }

  /** Transitions an auction to {@code RUNNING} and schedules automatic server-clock closing. */
  public void start(Auction auction) {
    auction.changeStatus(AuctionStatus.RUNNING);
    scheduler.scheduleAtFixedRate(
        () -> {
          if (auction.getStatus() == AuctionStatus.RUNNING) {
            auction.closeIfExpired(Instant.now());
          }
        },
        0,
        50,
        TimeUnit.MILLISECONDS);
  }

  /** Places a bid on a managed auction using server time. */
  public BidTransaction placeBid(String auctionId, String bidderId, long amount)
      throws AuctionClosedException, InvalidBidException {
    Auction auction = auctions.get(auctionId);
    if (auction == null) {
      throw new AuctionException("Không tìm thấy phiên " + auctionId);
    }
    return auction.placeBid(bidderId, amount, Instant.now());
  }

  /** Returns a managed auction by identifier, or {@code null} if absent. */
  public Auction find(String auctionId) {
    return auctionId == null ? null : auctions.get(auctionId);
  }

  /** Shuts down the background auto-close scheduler. */
  public void shutdown() {
    scheduler.shutdownNow();
  }
}
