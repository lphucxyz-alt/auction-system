package com.auction.common.model;

public class Bidder extends User {
    public Bidder(String id, String username, String passwordHash) {
        super(id, username, passwordHash, Role.BIDDER);
    }
}