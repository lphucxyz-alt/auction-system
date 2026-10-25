package com.auction.server.service;

import com.auction.common.exception.AuthenticationException;
import com.auction.common.exception.InvalidArgumentException;
import com.auction.common.model.Role;
import com.auction.common.model.User;
import com.auction.server.dao.InMemoryUserDao;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

public class UserServiceTest {
    private UserService userService;

    @BeforeEach
    void setUp() {
        // Trước mỗi bài test, tạo mới service để dữ liệu không bị dính với nhau
        userService = new UserService(new InMemoryUserDao());
    }

    // ================= TEST ĐĂNG KÝ =================

    @Test
    void testDangKyThanhCong() {
        User user = userService.register("alice", "123456", Role.BIDDER);
        
        assertNotNull(user); // Phải tạo ra user
        assertEquals("alice", user.getUsername()); // Đúng tên
        assertNotEquals("123456", user.getPasswordHash()); // Phải bị băm, không lưu thô
    }

    @Test
    void testDangKyTrungUsername() {
        // Đăng ký lần 1
        userService.register("alice", "123456", Role.BIDDER);
        
        // Đăng ký lần 2 trùng tên -> Phải văng lỗi
        assertThrows(InvalidArgumentException.class, () -> {
            userService.register("alice", "abcdef", Role.SELLER);
        });
    }

    @Test
    void testDangKyMatKhauQuaNgan() {
        assertThrows(InvalidArgumentException.class, () -> {
            userService.register("bob", "123", Role.SELLER); // Pass dưới 6 ký tự
        });
    }

    // ================= TEST ĐĂNG NHẬP =================

    @Test
    void testDangNhapThanhCong() {
        userService.register("alice", "123456", Role.BIDDER);
        
        // Đăng nhập đúng mật khẩu
        User user = userService.login("alice", "123456");
        assertEquals("alice", user.getUsername());
    }

    @Test
    void testDangNhapSaiMatKhau() {
        userService.register("alice", "123456", Role.BIDDER);
        
        // Đăng nhập sai pass -> Phải văng lỗi
        assertThrows(AuthenticationException.class, () -> {
            userService.login("alice", "sai-mat-khau");
        });
    }

    @Test
    void testDangNhapTaiKhoanKhongTonTai() {
        assertThrows(AuthenticationException.class, () -> {
            userService.login("nguoi_la", "123456");
        });
    }
}