package com.auction.server;

/** Application failure carrying a stable protocol error code for client display. */
public final class ApiException extends RuntimeException {
  private final String code;

  /** Creates an exception with the protocol error {@code code} and human-readable message. */
  public ApiException(String code, String message) {
    super(message);
    this.code = code;
  }

  public String getCode() {
    return code;
  }
}
