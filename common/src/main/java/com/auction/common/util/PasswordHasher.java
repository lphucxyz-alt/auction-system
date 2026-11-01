package com.auction.common.util;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.HexFormat;

public class PasswordHasher {
    private static final int SALT_LENGTH = 16;
    private static final SecureRandom RANDOM = new SecureRandom();

    public static String hash(String password) {
        if (password == null) {
            throw new IllegalArgumentException("Mật khẩu không được null");
        }
        byte[] salt = new byte[SALT_LENGTH];
        RANDOM.nextBytes(salt);
        String saltHex = HexFormat.of().formatHex(salt);
        String digestHex = sha256Hex(saltHex + password);
        return saltHex + "$" + digestHex;
    }

    public static boolean verify(String password, String storedHash) {
        if (password == null || storedHash == null) {
            return false;
        }
        int sep = storedHash.indexOf('$');
        if (sep <= 0 || sep == storedHash.length() - 1) {
            return false;
        }
        String saltHex = storedHash.substring(0, sep);
        String expectedHex = storedHash.substring(sep + 1);
        String actualHex = sha256Hex(saltHex + password);
        return MessageDigest.isEqual(
                expectedHex.getBytes(StandardCharsets.UTF_8),
                actualHex.getBytes(StandardCharsets.UTF_8)
        );
    }

    private static String sha256Hex(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] hashBytes = md.digest(input.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hashBytes);
        } catch (Exception e) {
            throw new RuntimeException("Lỗi băm mật khẩu", e);
        }
    }
}
