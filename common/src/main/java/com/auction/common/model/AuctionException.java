package com.auction.common.model;

/** Unchecked base exception for auction domain errors. */
public class AuctionException extends RuntimeException {
  public AuctionException(String message) {
    super(message);
  }
}
