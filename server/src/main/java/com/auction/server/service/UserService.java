package com.auction.server.service;

import com.auction.common.exception.AuthenticationException;
import com.auction.common.exception.InvalidArgumentException;
import com.auction.common.model.*;
import com.auction.common.util.PasswordHasher;
import com.auction.server.dao.UserDao;

public class UserService {
    private final UserDao userDao;

    public UserService(UserDao userDao) { this.userDao = userDao; }

    public User register(String username, String password, Role role) {
        if (username == null || username.trim().isEmpty())
            throw new InvalidArgumentException("Username không được để trống!");
        if (password == null || password.length() < 6)
            throw new InvalidArgumentException("Mật khẩu phải từ 6 ký tự!");
        if (role == null)
            throw new InvalidArgumentException("Vai trò (role) không được null!");

        String hashed = PasswordHasher.hash(password);
        User u = switch (role) {
            case BIDDER -> new Bidder(username, hashed);
            case SELLER -> new Seller(username, hashed);
            case ADMIN -> new Admin(username, hashed);
        };
        if (!userDao.saveIfAbsent(u))
            throw new InvalidArgumentException("Username đã tồn tại!");
        return u;
    }

    public User login(String username, String password) {
        if (username == null || password == null)
            throw new AuthenticationException("Sai tài khoản hoặc mật khẩu!");
        User u = userDao.findByUsername(username);
        if (u == null || !PasswordHasher.verify(password, u.getPasswordHash()))
            throw new AuthenticationException("Sai tài khoản hoặc mật khẩu!");
        return u;
    }
}
