package com.auction.common.model;

/** Functional observer notified with rich bid event details after a bid is placed. */
@FunctionalInterface
public interface AuctionObserver {
  /**
   * Called after a valid bid is placed and committed.
   *
   * @param event bid event containing auction, bidder, prices, timestamp, and version
   */
  void onBidPlaced(BidEvent event);
}
