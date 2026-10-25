package com.auction.common.util;

import java.security.MessageDigest;

public class PasswordHasher {
    // Hàm băm mật khẩu bằng SHA-256 (để không lưu mật khẩu thô)
    public static String hash(String password) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] hashBytes = md.digest(password.getBytes());
            // Chuyển mảng byte thành chuỗi Hex cho dễ lưu
            StringBuilder hexString = new StringBuilder();
            for (byte b : hashBytes) {
                hexString.append(String.format("%02x", b));
            }
            return hexString.toString();
        } catch (Exception e) {
            throw new RuntimeException("Lỗi băm mật khẩu");
        }
    }
}