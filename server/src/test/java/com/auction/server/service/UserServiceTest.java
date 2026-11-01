package com.auction.server.service;

import com.auction.common.exception.AuthenticationException;
import com.auction.common.exception.InvalidArgumentException;
import com.auction.common.model.Role;
import com.auction.common.model.User;
import com.auction.common.util.PasswordHasher;
import com.auction.server.dao.InMemoryUserDao;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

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
        assertTrue(user.getPasswordHash().contains("$"));
    }

    @Test
    void testDangKyTrungUsername() {
        userService.register("alice", "123456", Role.BIDDER);

        assertThrows(InvalidArgumentException.class, () -> {
            userService.register("alice", "abcdef", Role.SELLER);
        });
    }

    @Test
    void testDangKyMatKhauQuaNgan() {
        assertThrows(InvalidArgumentException.class, () -> {
            userService.register("bob", "123", Role.SELLER);
        });
    }

    @Test
    void testDangKyRoleNull() {
        assertThrows(InvalidArgumentException.class, () -> {
            userService.register("bob", "123456", null);
        });
    }

    @Test
    void testDangKyDaLuongCungUsernameChiMotThanhCong() throws InterruptedException {
        int threads = 20;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch ready = new CountDownLatch(threads);
        CountDownLatch start = new CountDownLatch(1);
        CountDownLatch done = new CountDownLatch(threads);
        AtomicInteger successCount = new AtomicInteger(0);

        for (int i = 0; i < threads; i++) {
            pool.submit(() -> {
                ready.countDown();
                try {
                    start.await();
                    userService.register("concurrent_user", "123456", Role.BIDDER);
                    successCount.incrementAndGet();
                } catch (InvalidArgumentException ignored) {
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                } finally {
                    done.countDown();
                }
            });
        }

        ready.await();
        start.countDown();
        done.await();
        pool.shutdown();

        assertEquals(1, successCount.get());
    }

    @Test
    void testIdKhongBiTrungKhiDangKyNhieuLan() {
        Set<String> ids = new HashSet<>();
        for (int i = 0; i < 200; i++) {
            User u = userService.register("user_" + i, "123456", Role.BIDDER);
            ids.add(u.getId());
        }
        assertEquals(200, ids.size());
    }

    @Test
    void testCungMatKhauRaChuoiBamKhacNhauNhungVerifyDung() {
        String h1 = PasswordHasher.hash("123456");
        String h2 = PasswordHasher.hash("123456");
        assertNotEquals(h1, h2);
        assertTrue(PasswordHasher.verify("123456", h1));
        assertTrue(PasswordHasher.verify("123456", h2));
    }

    @Test
    void testDangNhapThanhCong() {
        userService.register("alice", "123456", Role.BIDDER);

        User user = userService.login("alice", "123456");
        assertEquals("alice", user.getUsername());
    }

    @Test
    void testDangNhapSaiMatKhau() {
        userService.register("alice", "123456", Role.BIDDER);

        assertThrows(AuthenticationException.class, () -> {
            userService.login("alice", "sai-mat-khau");
        });
    }

    @Test
    void testDangNhapMatKhauHoacUsernameNull() {
        userService.register("alice", "123456", Role.BIDDER);

        assertThrows(AuthenticationException.class, () -> {
            userService.login("alice", null);
        });
        assertThrows(AuthenticationException.class, () -> {
            userService.login(null, "123456");
        });
    }

    @Test
    void testDangNhapTaiKhoanKhongTonTai() {
        assertThrows(AuthenticationException.class, () -> {
            userService.login("nguoi_la", "123456");
        });
    }
}
