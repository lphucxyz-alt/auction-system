package com.auction.common.model;

/** Observer notified when an auction accepts a new bid. */
@FunctionalInterface
public interface BidListener {
  /**
   * Called after a bid is committed to the auction history.
   *
   * @param auctionId identifier of the auction that accepted the bid
   * @param bid committed bid transaction
   */
  void onNewBid(String auctionId, BidTransaction bid);
}
