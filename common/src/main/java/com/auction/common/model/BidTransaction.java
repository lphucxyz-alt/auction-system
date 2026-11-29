package com.auction.common.model;

import java.io.Serializable;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;

/** Immutable record of an accepted bid in an auction's history. */
public final class BidTransaction extends Entity implements Serializable {
  private static final long serialVersionUID = 1L;

  private final String bidderId;
  private final transient Bidder bidder;
  private final long amount;
  private final Instant time;

  /**
   * Creates a bid transaction using a bidder identifier and instant timestamp.
   *
   * @param bidderId bidder identifier
   * @param amount accepted bid amount in VND
   * @param time commit timestamp (defaults to {@link Instant#now()} if null)
   */
  public BidTransaction(String bidderId, long amount, Instant time) {
    this.bidderId = bidderId != null ? bidderId : "";
    this.bidder = new Bidder(this.bidderId, "");
    this.amount = amount;
    this.time = time != null ? time : Instant.now();
  }

  /**
   * Creates a bid transaction from a {@link Bidder} instance and local timestamp.
   *
   * @param bidder bidder placing the bid
   * @param amount accepted bid amount in VND
   * @param bidTime commit timestamp (defaults to {@link Instant#now()} if null)
   */
  public BidTransaction(Bidder bidder, double amount, LocalDateTime bidTime) {
    this.bidder = bidder;
    this.bidderId = bidder != null ? bidder.getUsername() : "";
    this.amount = (long) amount;
    this.time =
        bidTime != null ? bidTime.atZone(ZoneId.systemDefault()).toInstant() : Instant.now();
  }

  public String getBidderId() {
    return bidderId;
  }

  public Bidder getBidder() {
    return bidder != null ? bidder : new Bidder(bidderId, "");
  }

  public long getAmount() {
    return amount;
  }

  public double getPrice() {
    return (double) amount;
  }

  public Instant getTime() {
    return time;
  }

  public LocalDateTime getBidTime() {
    return time.atZone(ZoneId.systemDefault()).toLocalDateTime();
  }
}
