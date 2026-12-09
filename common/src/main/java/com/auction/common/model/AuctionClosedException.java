package com.auction.common.model;

/** Checked exception thrown when a bid is attempted outside an active running auction. */
public class AuctionClosedException extends Exception {
  /** Creates a closed-auction exception with the specified detail message. */
  public AuctionClosedException(String message) {
    super(message);
  }
}
