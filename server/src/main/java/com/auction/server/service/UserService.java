package com.auction.server.service;

import com.auction.common.exception.AuthenticationException;
import com.auction.common.exception.InvalidArgumentException;
import com.auction.common.model.Admin;
import com.auction.common.model.Bidder;
import com.auction.common.model.Role;
import com.auction.common.model.Seller;
import com.auction.common.model.User;
import com.auction.common.util.PasswordHasher;
import com.auction.server.dao.UserDao;

/** Thread-safe account registration and PBKDF2-backed authentication service. */
public class UserService {
  private final UserDao userDao;

  /** Creates a user service backed by the given {@link UserDao}. */
  public UserService(UserDao userDao) {
    this.userDao = userDao;
  }

  /** Validates credentials, hashes the password with PBKDF2, and registers a unique user. */
  public User register(String username, String password, Role role) {
    String normalizedUsername = (username != null) ? username.trim() : null;

    if (normalizedUsername == null || normalizedUsername.isEmpty()) {
      throw new InvalidArgumentException("Username không được để trống!");
    }
    if (password == null || password.length() < 6) {
      throw new InvalidArgumentException("Mật khẩu phải từ 6 ký tự!");
    }
    if (role == null) {
      throw new InvalidArgumentException("Vai trò (role) không được null!");
    }

    String hashed = PasswordHasher.hash(password);
    User user = switch (role) {
      case BIDDER -> new Bidder(normalizedUsername, hashed);
      case SELLER -> new Seller(normalizedUsername, hashed);
      case ADMIN -> new Admin(normalizedUsername, hashed);
    };

    if (!userDao.saveIfAbsent(user)) {
      throw new InvalidArgumentException("Username đã tồn tại!");
    }
    return user;
  }

  /** Authenticates an account without revealing whether the username or password was wrong. */
  public User login(String username, String password) {
    String normalizedUsername = (username != null) ? username.trim() : null;

    if (normalizedUsername == null || password == null) {
      throw new AuthenticationException("Sai tài khoản hoặc mật khẩu!");
    }

    User user = userDao.findByUsername(normalizedUsername);
    if (user == null || !PasswordHasher.verify(password, user.getPasswordHash())) {
      throw new AuthenticationException("Sai tài khoản hoặc mật khẩu!");
    }

    return user;
  }
}
