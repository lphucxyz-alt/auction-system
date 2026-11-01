package com.auction.common.exception;

// Lỗi khi đăng nhập sai tài khoản/mật khẩu
public class AuthenticationException extends RuntimeException {
    public AuthenticationException(String message) {
        super(message);
    }
}