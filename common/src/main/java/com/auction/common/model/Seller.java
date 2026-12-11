package com.auction.common.model;

/** Seller account capable of creating and managing auctions. */
public class Seller extends User {
  private static final long serialVersionUID = 1L;

  public Seller(String username, String email, String passwordHash) {
    super(username, email, passwordHash, Role.SELLER);
  }

  public Seller(String username, String passwordHash) {
    this(username, username + "@auction.local", passwordHash);
  }
}
