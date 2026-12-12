package com.auction.client;

import com.auction.common.exception.AuthenticationException;
import com.auction.common.exception.InvalidArgumentException;
import com.auction.common.model.Role;
import com.auction.common.util.PasswordHasher;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
/** In-memory storage for offline test user accounts. */

public final class LocalAuthStorage {
  /**
   * Immutable user credential record.
   *
   * @param username account username
   * @param passwordHash hashed password string
   * @param role assigned user role
   */
  public record StoredAccount(String username, String passwordHash, Role role) {}

  private static final Map<String, StoredAccount> ACCOUNTS = new ConcurrentHashMap<>();

  static {
    ACCOUNTS.put(
        "seller", new StoredAccount("seller", PasswordHasher.hash("123456"), Role.SELLER));
    ACCOUNTS.put(
        "alice", new StoredAccount("alice", PasswordHasher.hash("123456"), Role.BIDDER));
    ACCOUNTS.put(
        "admin", new StoredAccount("admin", PasswordHasher.hash("123456"), Role.ADMIN));
  }

  private LocalAuthStorage() {}

  /** Registers an offline test account. */
  public static void register(String username, String password) {
    if (username == null || username.trim().isEmpty()) {
      throw new InvalidArgumentException("Tên đăng nhập không được để trống!");
    }
    if (password == null || password.length() < 6) {
      throw new InvalidArgumentException("Mật khẩu phải từ 6 ký tự trở lên!");
    }
    String key = username.trim().toLowerCase(Locale.ROOT);
    if (ACCOUNTS.containsKey(key)) {
      throw new InvalidArgumentException("Tài khoản '" + username + "' đã tồn tại!");
    }
    ACCOUNTS.put(
        key, new StoredAccount(username.trim(), PasswordHasher.hash(password), Role.BIDDER));
  }

  /** Verifies credentials against the offline test store. */
  public static StoredAccount login(String username, String password) {
    if (username == null
        || password == null
        || username.trim().isEmpty()
        || password.isEmpty()) {
      throw new AuthenticationException("Vui lòng nhập đầy đủ tài khoản và mật khẩu!");
    }
    StoredAccount acc = ACCOUNTS.get(username.trim().toLowerCase(Locale.ROOT));
    if (acc == null || !PasswordHasher.verify(password, acc.passwordHash())) {
      throw new AuthenticationException("Sai tài khoản hoặc mật khẩu!");
    }
    return acc;
  }
}

