package com.auction.server.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.auction.common.exception.AuthenticationException;
import com.auction.common.exception.InvalidArgumentException;
import com.auction.common.model.Role;
import com.auction.common.model.User;
import com.auction.common.util.PasswordHasher;
import com.auction.server.dao.InMemoryUserDao;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Unit tests for {@link UserService} registration, authentication, and PBKDF2 hashing. */
public class UserServiceTest {
  private UserService userService;

  @BeforeEach
  void setUp() {
    userService = new UserService(new InMemoryUserDao());
  }

  @Test
  void testDangKyThanhCong() {
    User user = userService.register("alice", "123456", Role.BIDDER);
    assertNotNull(user);
    assertEquals("alice", user.getUsername());
    assertNotEquals("123456", user.getPasswordHash());
  }

  @Test
  void testDangKyTrungTenKhacHoaThuongVaKhoangTrang() {
    userService.register("Alice", "123456", Role.BIDDER);
    assertThrows(
        InvalidArgumentException.class, () -> userService.register("alice", "abcdef", Role.SELLER));
    assertThrows(
        InvalidArgumentException.class,
        () -> userService.register("  Alice  ", "abcdef", Role.SELLER));
  }

  @Test
  void testDangKyNullVaRong() {
    assertThrows(
        InvalidArgumentException.class, () -> userService.register(null, "123456", Role.BIDDER));
    assertThrows(
        InvalidArgumentException.class, () -> userService.register("   ", "123456", Role.BIDDER));
    assertThrows(
        InvalidArgumentException.class, () -> userService.register("bob", null, Role.BIDDER));
  }

  @Test
  void testDangKyRoleNull() {
    assertThrows(
        InvalidArgumentException.class, () -> userService.register("bob", "123456", null));
  }

  @Test
  void testDangKyCanhTranhChiMotNguoiThanhCong() throws InterruptedException {
    int threads = 10;
    ExecutorService pool = Executors.newFixedThreadPool(threads);
    CountDownLatch start = new CountDownLatch(1);
    CountDownLatch done = new CountDownLatch(threads);
    AtomicInteger successCount = new AtomicInteger(0);

    for (int i = 0; i < threads; i++) {
      pool.submit(
          () -> {
            try {
              start.await();
              userService.register("concurrent", "123456", Role.BIDDER);
              successCount.incrementAndGet();
            } catch (Exception ignored) {
              // Concurrent duplicate registrations are rejected atomically.
            } finally {
              done.countDown();
            }
          });
    }
    start.countDown();
    done.await();
    pool.shutdown();
    assertEquals(1, successCount.get());
  }

  @Test
  void testDangNhapThanhCong() {
    userService.register("alice", "123456", Role.BIDDER);
    User user = userService.login("  alice  ", "123456");
    assertEquals("alice", user.getUsername());
  }

  @Test
  void testDangNhapSaiMatKhau() {
    userService.register("alice", "123456", Role.BIDDER);
    assertThrows(AuthenticationException.class, () -> userService.login("alice", "wrong-pass"));
  }

  @Test
  void testDangNhapKhongTonTai() {
    assertThrows(AuthenticationException.class, () -> userService.login("nobody", "123456"));
  }

  @Test
  void testSaltKhacNhau() {
    String h1 = PasswordHasher.hash("123456");
    String h2 = PasswordHasher.hash("123456");
    assertNotEquals(h1, h2);
    assertTrue(PasswordHasher.verify("123456", h1));
    assertTrue(PasswordHasher.verify("123456", h2));
  }

  @Test
  void testMalformedHashKhongLamCrash() {
    assertFalse(PasswordHasher.verify("123456", "sai-cau-truc"));
    assertFalse(PasswordHasher.verify("123456", "pbkdf2$sai$sai$sai"));
    assertFalse(PasswordHasher.verify("123456", null));
  }

  @Test
  void testLegacySha256TuongThichNguoc() throws Exception {
    String saltHex = "61626364";
    MessageDigest md = MessageDigest.getInstance("SHA-256");
    String digestHex =
        HexFormat.of().formatHex(md.digest((saltHex + "123456").getBytes(StandardCharsets.UTF_8)));
    String legacyHash = saltHex + "$" + digestHex;
    assertTrue(PasswordHasher.verify("123456", legacyHash));
    assertFalse(PasswordHasher.verify("wrong", legacyHash));
  }
}
