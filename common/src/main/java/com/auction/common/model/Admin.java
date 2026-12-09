package com.auction.common.model;

/** Administrator account with moderation privileges. */
public class Admin extends User {
  private static final long serialVersionUID = 1L;

  public Admin(String username, String email, String passwordHash) {
    super(username, email, passwordHash, Role.ADMIN);
  }

  public Admin(String username, String passwordHash) {
    this(username, username + "@auction.local", passwordHash);
  }
}
