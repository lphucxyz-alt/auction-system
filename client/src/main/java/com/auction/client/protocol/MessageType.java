package com.auction.client.protocol;

/** Protocol message type constants used by the JavaFX client. */
public final class MessageType {
    private MessageType() {}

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
    public static final String PAY_AUCTION = "PAY_AUCTION";
    public static final String LIST_USERS = "LIST_USERS";

    public static final String RESULT = "RESULT";
    public static final String ERROR = "ERROR";
    public static final String NEW_BID = "NEW_BID";
    public static final String AUCTION_UPDATED = "AUCTION_UPDATED";
    public static final String AUCTION_FINISHED = "AUCTION_FINISHED";
    public static final String AUCTION_DELETED = "AUCTION_DELETED";
    public static final String KICKED_OUT = "KICKED_OUT";
}





