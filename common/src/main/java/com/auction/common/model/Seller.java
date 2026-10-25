package com.auction.common.model;

public class Seller extends User {
    public Seller(String id, String username, String passwordHash) {
        super(id, username, passwordHash, Role.SELLER);
    }
}