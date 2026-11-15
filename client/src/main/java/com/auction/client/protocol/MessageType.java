package com.auction.client.protocol;

public final class MessageType {
    private MessageType() {}

    public static final String REGISTER = "REGISTER";
    public static final String LOGIN = "LOGIN";
    public static final String LIST_AUCTIONS = "LIST_AUCTIONS";
    public static final String PLACE_BID = "PLACE_BID";
    public static final String SUBSCRIBE = "SUBSCRIBE";

    public static final String RESULT = "RESULT";
    public static final String ERROR = "ERROR";

    public static final String NEW_BID = "NEW_BID";
    public static final String AUCTION_FINISHED = "AUCTION_FINISHED";
    public static final String KICKED_OUT = "KICKED_OUT";
}

