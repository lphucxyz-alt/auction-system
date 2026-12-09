package com.auction.server.protocol;

/** Standard protocol error codes shared between the socket server and clients. */
public final class ErrorCode {
  private ErrorCode() {}

  public static final String BAD_REQUEST = "BAD_REQUEST";
  public static final String AUTH_FAILED = "AUTH_FAILED";
  public static final String NOT_LOGGED_IN = "NOT_LOGGED_IN";
  public static final String FORBIDDEN = "FORBIDDEN";
  public static final String NOT_FOUND = "NOT_FOUND";
  public static final String INVALID_BID = "INVALID_BID";
  public static final String AUCTION_CLOSED = "AUCTION_CLOSED";
  public static final String CONFLICT = "CONFLICT";
  public static final String STORAGE_ERROR = "STORAGE_ERROR";
  public static final String INTERNAL = "INTERNAL";
}
