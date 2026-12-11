package com.auction.common.model;

/** Bidder account capable of placing bids on active auctions. */
public class Bidder extends User {
  private static final long serialVersionUID = 1L;

  public Bidder(String username, String email, String passwordHash) {
    super(username, email, passwordHash, Role.BIDDER);
  }

  public Bidder(String username, String passwordHash) {
    this(username, username + "@auction.local", passwordHash);
  }
}
