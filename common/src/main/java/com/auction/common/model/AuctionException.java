package com.auction.common.model;

/** Base runtime exception for invalid auction lifecycle or domain operations. */
public class AuctionException extends RuntimeException {
  /** Creates an auction exception with the specified detail message. */
  public AuctionException(String message) {
    super(message);
  }
}
