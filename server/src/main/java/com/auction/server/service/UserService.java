package com.auction.server.service;

import com.auction.common.exception.AuthenticationException;
import com.auction.common.exception.InvalidArgumentException;
import com.auction.common.model.*;
import com.auction.common.util.PasswordHasher;
import com.auction.server.dao.UserDao;

public class UserService {
    private UserDao userDao;

    // Truyền DAO vào để dễ test và thay thế sau này (Dependency Injection)
    public UserService(UserDao userDao) {
        this.userDao = userDao;
    }

    // 1. CHỨC NĂNG ĐĂNG KÝ
    public User register(String username, String password, Role role) {
        // Kiểm tra dữ liệu đầu vào (Validate)
        if (username == null || username.trim().isEmpty()) {
            throw new InvalidArgumentException("Username không được để trống!");
        }
        if (password == null || password.length() < 6) {
            throw new InvalidArgumentException("Mật khẩu phải từ 6 ký tự!");
        }
        if (userDao.existsByUsername(username)) {
            throw new InvalidArgumentException("Username đã tồn tại!");
        }

        // Băm mật khẩu trước khi lưu
        String hashedPassword = PasswordHasher.hash(password);
        
        // Tạo ID tự động bằng thời gian hiện tại cho đơn giản (không dùng UUID cho phức tạp)
        String id = String.valueOf(System.currentTimeMillis());
        User newUser = null;

        // Phân vai (Dùng if-else cho dễ hiểu với người mới)
        if (role == Role.BIDDER) {
            newUser = new Bidder(id, username, hashedPassword);
        } else if (role == Role.SELLER) {
            newUser = new Seller(id, username, hashedPassword);
        } else if (role == Role.ADMIN) {
            newUser = new Admin(id, username, hashedPassword);
        }

        userDao.save(newUser);
        return newUser;
    }

    // 2. CHỨC NĂNG ĐĂNG NHẬP
    public User login(String username, String password) {
        // Tìm user trong DB (RAM)
        User user = userDao.findByUsername(username);

        // Nếu không tìm thấy, hoặc mật khẩu băm không khớp -> Báo lỗi chung chung để bảo mật
        if (user == null || !user.getPasswordHash().equals(PasswordHasher.hash(password))) {
            throw new AuthenticationException("Sai tài khoản hoặc mật khẩu!");
        }

        return user; // Đăng nhập thành công
    }
}