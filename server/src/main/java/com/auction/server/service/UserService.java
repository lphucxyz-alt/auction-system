package com.auction.server.service;

import com.auction.common.exception.AuthenticationException;
import com.auction.common.exception.InvalidArgumentException;
import com.auction.common.model.*;
import com.auction.common.util.PasswordHasher;
import com.auction.server.dao.UserDao;

public class UserService {
    private final UserDao userDao;

    public UserService(UserDao userDao) { 
        this.userDao = userDao; 
    }

    public User register(String username, String password, Role role) {
        // Chuẩn hóa tên (trim + lowercase) trước khi lưu
        String normalizedUsername = (username != null) ? username.trim() : null;
        
        if (normalizedUsername == null || normalizedUsername.isEmpty())
            throw new InvalidArgumentException("Username không được để trống!");
        if (password == null || password.length() < 6)
            throw new InvalidArgumentException("Mật khẩu phải từ 6 ký tự!");
        if (role == null)
            throw new InvalidArgumentException("Vai trò (role) không được null!");

        String hashed = PasswordHasher.hash(password);
        User u = switch (role) {
            case BIDDER -> new Bidder(normalizedUsername, hashed);
            case SELLER -> new Seller(normalizedUsername, hashed);
            case ADMIN -> new Admin(normalizedUsername, hashed);
        };
        
        // Lưu vào DAO (sử dụng saveIfAbsent để chống ghi đè khi đa luồng)
        if (!userDao.saveIfAbsent(u))
            throw new InvalidArgumentException("Username đã tồn tại!");
        return u;
    }

    public User login(String username, String password) {
        String normalizedUsername = (username != null) ? username.trim() : null;
        
        if (normalizedUsername == null || password == null)
            throw new AuthenticationException("Sai tài khoản hoặc mật khẩu!");
            
        User u = userDao.findByUsername(normalizedUsername);
        
        // YÊU CẦU: Cùng 1 message cho cả 2 trường hợp sai user hoặc sai pass
        if (u == null || !PasswordHasher.verify(password, u.getPasswordHash()))
            throw new AuthenticationException("Sai tài khoản hoặc mật khẩu!");
            
        return u;
    }
}