package com.auction.common.model;

/** Checked exception thrown when an action targets a closed auction. */
public class AuctionClosedException extends Exception {
  public AuctionClosedException(String message) {
    super(message);
  }
}
