package com.auction.common.view;

import com.auction.common.model.Role;
import com.auction.common.model.User;
import java.io.Serializable;

/** Immutable public projection of a {@link User} excluding sensitive credentials. */
public class UserView implements Serializable {

  private static final long serialVersionUID = 1L;

  private final String id;
  private final String username;
  private final Role role;

  /** Creates a public user view from an id, username, and role. */
  public UserView(String id, String username, Role role) {
    this.id = id;
    this.username = username;
    this.role = role;
  }

  /** Builds a {@link UserView} snapshot from the given domain {@link User}. */
  public static UserView from(User user) {
    if (user == null) {
      throw new IllegalArgumentException("User cannot be null");
    }

    return new UserView(user.getId(), user.getUsername(), user.getRole());
  }

  public String getId() {
    return id;
  }

  public String getUsername() {
    return username;
  }

  public Role getRole() {
    return role;
  }
}
