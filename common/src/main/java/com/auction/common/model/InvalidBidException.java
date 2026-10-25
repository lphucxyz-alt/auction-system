package com.auction.common.model;

public class InvalidBidException extends Exception {
    public InvalidBidException(String message) {
        super(message);
    }
}
