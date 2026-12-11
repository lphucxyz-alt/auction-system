package com.auction.common.model;

/** Checked exception thrown when a submitted bid violates auction rules. */
public class InvalidBidException extends Exception {
  public InvalidBidException(String message) {
    super(message);
  }
}
