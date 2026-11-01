package com.auction.server.service;

import com.auction.common.exception.AuthenticationException;
import com.auction.common.exception.InvalidArgumentException;
import com.auction.common.model.*;
import com.auction.common.util.PasswordHasher;
import com.auction.server.dao.UserDao;
import java.util.UUID;

public class UserService {
    private final UserDao userDao;

    public UserService(UserDao userDao) {
        this.userDao = userDao;
    }

    public User register(String username, String password, Role role) {
        if (username == null || username.trim().isEmpty()) {
            throw new InvalidArgumentException("Username không được để trống!");
        }
        if (password == null || password.length() < 6) {
            throw new InvalidArgumentException("Mật khẩu phải từ 6 ký tự!");
        }
        if (role == null) {
            throw new InvalidArgumentException("Vai trò (role) không được null!");
        }

        String hashedPassword = PasswordHasher.hash(password);
        String id = UUID.randomUUID().toString();
        User newUser;

        if (role == Role.BIDDER) {
            newUser = new Bidder(id, username, hashedPassword);
        } else if (role == Role.SELLER) {
            newUser = new Seller(id, username, hashedPassword);
        } else if (role == Role.ADMIN) {
            newUser = new Admin(id, username, hashedPassword);
        } else {
            throw new InvalidArgumentException("Vai trò không hợp lệ!");
        }

        if (!userDao.saveIfAbsent(newUser)) {
            throw new InvalidArgumentException("Username đã tồn tại!");
        }
        return newUser;
    }

    public User login(String username, String password) {
        if (username == null || password == null) {
            throw new AuthenticationException("Sai tài khoản hoặc mật khẩu!");
        }
        User user = userDao.findByUsername(username);
        if (user == null || !PasswordHasher.verify(password, user.getPasswordHash())) {
            throw new AuthenticationException("Sai tài khoản hoặc mật khẩu!");
        }
        return user;
    }
}
