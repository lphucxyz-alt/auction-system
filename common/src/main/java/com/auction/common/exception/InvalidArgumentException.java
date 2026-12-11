package com.auction.common.exception;

/** Thrown when user input violates domain validation rules. */
public class InvalidArgumentException extends RuntimeException {
  public InvalidArgumentException(String message) {
    super(message);
  }
}
