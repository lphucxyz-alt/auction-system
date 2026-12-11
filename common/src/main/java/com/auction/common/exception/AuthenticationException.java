package com.auction.common.exception;

/** Thrown when user authentication fails due to invalid credentials. */
public class AuthenticationException extends RuntimeException {
  public AuthenticationException(String message) {
    super(message);
  }
}
