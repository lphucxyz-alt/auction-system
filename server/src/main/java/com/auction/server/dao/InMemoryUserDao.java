package com.auction.server.dao;
import com.auction.common.model.User;
import java.util.*;

public class InMemoryUserDao implements UserDao {
    // Dùng Map để lưu cho nhanh, key là username
    private Map<String, User> storage = new HashMap<>();

    @Override
    public void save(User user) {
        storage.put(user.getUsername().toLowerCase(), user);
    }

    @Override
    public User findByUsername(String username) {
        // Trả về null nếu không tìm thấy
        return storage.get(username.toLowerCase());
    }

    @Override
    public List<User> findAll() {
        return new ArrayList<>(storage.values());
    }

    @Override
    public boolean existsByUsername(String username) {
        return storage.containsKey(username.toLowerCase());
    }
}