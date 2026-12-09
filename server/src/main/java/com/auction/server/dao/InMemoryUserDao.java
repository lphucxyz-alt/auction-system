package com.auction.server.dao;

import com.auction.common.model.User;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Thread-safe in-memory {@link UserDao} keyed by trimmed lowercase username. */
public class InMemoryUserDao implements UserDao {
  private final Map<String, User> storage = new ConcurrentHashMap<>();

  private String normalize(String username) {
    return username == null ? null : username.trim().toLowerCase(Locale.ROOT);
  }

  @Override
  public void save(User user) {
    if (user == null) {
      throw new IllegalArgumentException("User không được null");
    }
    storage.put(normalize(user.getUsername()), user);
  }

  @Override
  public boolean saveIfAbsent(User user) {
    if (user == null) {
      throw new IllegalArgumentException("User không được null");
    }
    return storage.putIfAbsent(normalize(user.getUsername()), user) == null;
  }

  @Override
  public User findByUsername(String username) {
    String key = normalize(username);
    return key == null ? null : storage.get(key);
  }

  @Override
  public List<User> findAll() {
    return new ArrayList<>(storage.values());
  }

  @Override
  public boolean existsByUsername(String username) {
    String key = normalize(username);
    return key != null && storage.containsKey(key);
  }
}
