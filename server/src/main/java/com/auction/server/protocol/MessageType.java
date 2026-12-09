package com.auction.server.protocol;

/** Protocol message types for client requests, server responses, and realtime push events. */
public final class MessageType {
  private MessageType() {}

  // Client -> Server requests
  public static final String REGISTER = "REGISTER";
  public static final String LOGIN = "LOGIN";
  public static final String LOGOUT = "LOGOUT";
  public static final String LIST_AUCTIONS = "LIST_AUCTIONS";
  public static final String GET_AUCTION = "GET_AUCTION";
  public static final String GET_HISTORY = "GET_HISTORY";
  public static final String SUBSCRIBE = "SUBSCRIBE";
  public static final String UNSUBSCRIBE = "UNSUBSCRIBE";
  public static final String CREATE_AUCTION = "CREATE_AUCTION";
  public static final String UPDATE_AUCTION = "UPDATE_AUCTION";
  public static final String DELETE_AUCTION = "DELETE_AUCTION";
  public static final String START_AUCTION = "START_AUCTION";
  public static final String CANCEL_AUCTION = "CANCEL_AUCTION";
  public static final String PLACE_BID = "PLACE_BID";
  public static final String AUTO_BID = "AUTO_BID";
  public static final String REMOVE_AUTO_BID = "REMOVE_AUTO_BID";
  public static final String PAY_AUCTION = "PAY_AUCTION";
  public static final String LIST_USERS = "LIST_USERS";

  // Server -> Client responses
  public static final String RESULT = "RESULT";
  public static final String ERROR = "ERROR";

  // Server -> Client realtime push events
  public static final String NEW_BID = "NEW_BID";
  public static final String AUCTION_UPDATED = "AUCTION_UPDATED";
  public static final String AUCTION_FINISHED = "AUCTION_FINISHED";
  public static final String AUCTION_DELETED = "AUCTION_DELETED";
  public static final String KICKED_OUT = "KICKED_OUT";
}
