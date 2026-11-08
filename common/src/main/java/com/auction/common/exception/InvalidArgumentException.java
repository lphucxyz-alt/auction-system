package com.auction.common.exception;

// Lỗi khi nhập liệu sai (ví dụ: mật khẩu quá ngắn, username bị trống)
public class InvalidArgumentException extends RuntimeException {
    public InvalidArgumentException(String message) {
        super(message);
    }
}