package com.auction.server.dao;

import com.auction.common.model.User;
import java.util.List;

/** Persistence contract for server-side user accounts. */
public interface UserDao {
  /** Stores or updates the supplied user account. */
  void save(User user);

  /** Atomically stores the account only when its normalized username does not exist yet. */
  boolean saveIfAbsent(User user);

  /** Looks up an account by normalized username, returning {@code null} if absent. */
  User findByUsername(String username);

  /** Returns a snapshot list of all stored accounts. */
  List<User> findAll();

  /** Checks whether a normalized username is already registered. */
  boolean existsByUsername(String username);
}
