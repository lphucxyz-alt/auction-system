package com.auction.server.dao;

import com.auction.common.model.User;
import java.util.List;

public interface UserDao {
    void save(User user);
    boolean saveIfAbsent(User user);
    User findByUsername(String username);
    List<User> findAll();
    boolean existsByUsername(String username);
}
