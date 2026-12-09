
package com.auction.common.model;

import java.time.LocalDateTime;

/**
 * Immutable event published to AuctionObserver instances
 * when a bid is accepted.
 */
public final class BidEvent {

  private final Auction auction;
  private final Bidder bidder;
  private final double amount;
  private final double previousPrice;
  private final LocalDateTime timestamp;
  private final long version;

  /**
   * Creates a bid event without an explicit version (defaults to 0).
   */
  public BidEvent(
          Auction auction,
          Bidder bidder,
          double amount,
          double previousPrice,
          LocalDateTime timestamp) {
    this(auction, bidder, amount, previousPrice, timestamp, 0L);
  }

  /**
   * Creates a bid event with explicit bid version.
   */
  public BidEvent(
          Auction auction,
          Bidder bidder,
          double amount,
          double previousPrice,
          LocalDateTime timestamp,
          long version) {

    if (auction == null || bidder == null || timestamp == null) {
      throw new IllegalArgumentException(
              "Auction, bidder và timestamp không được null");
    }

    if (!Double.isFinite(amount) || !Double.isFinite(previousPrice)) {
      throw new IllegalArgumentException(
              "Giá đặt phải là số thực hợp lệ");
    }

    // Kiểm tra giá không được âm
    if (amount < 0 || previousPrice < 0) {
      throw new IllegalArgumentException(
              "Giá đặt và giá trước đó không được âm");
    }

    this.auction = auction;
    this.bidder = bidder;
    this.amount = amount;
    this.previousPrice = previousPrice;
    this.timestamp = timestamp;
    this.version = version;
  }

  public Auction getAuction() {
    return auction;
  }

  public Bidder getBidder() {
    return bidder;
  }

  public double getAmount() {
    return amount;
  }

  public double getPreviousPrice() {
    return previousPrice;
  }

  public LocalDateTime getTimestamp() {
    return timestamp;
  }

  public long getVersion() {
    return version;
  }
}
