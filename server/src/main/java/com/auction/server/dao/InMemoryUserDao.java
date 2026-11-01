package com.auction.server.dao;

import com.auction.common.model.User;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class InMemoryUserDao implements UserDao {
    private final Map<String, User> storage = new ConcurrentHashMap<>();

    @Override
    public void save(User user) {
        storage.put(user.getUsername().toLowerCase(), user);
    }

    @Override
    public boolean saveIfAbsent(User user) {
        return storage.putIfAbsent(user.getUsername().toLowerCase(), user) == null;
    }

    @Override
    public User findByUsername(String username) {
        if (username == null) {
            return null;
        }
        return storage.get(username.toLowerCase());
    }

    @Override
    public List<User> findAll() {
        return new ArrayList<>(storage.values());
    }

    @Override
    public boolean existsByUsername(String username) {
        if (username == null) {
            return false;
        }
        return storage.containsKey(username.toLowerCase());
    }
}
