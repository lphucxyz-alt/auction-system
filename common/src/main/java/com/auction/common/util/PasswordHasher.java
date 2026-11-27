package com.auction.common.util;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

public class PasswordHasher {
    private static final int SALT_LENGTH = 16;
    private static final int ITERATIONS = 120_000;
    private static final int KEY_LENGTH = 256;
    private static final SecureRandom RANDOM = new SecureRandom();

    // Bam mat khau theo chuan PBKDF2 (bao mat cao)
    public static String hash(String password) {
        if (password == null) {
            throw new IllegalArgumentException("Mật khẩu không được null");
        }
        byte[] salt = new byte[SALT_LENGTH];
        RANDOM.nextBytes(salt);
        
        String saltBase64 = Base64.getEncoder().encodeToString(salt);
        String hashBase64 = Base64.getEncoder().encodeToString(pbkdf2(password, salt));
        
        // Dinh dang co phien ban: pbkdf2$120000$salt$hash
        return "pbkdf2$" + ITERATIONS + "$" + saltBase64 + "$" + hashBase64;
    }

    public static boolean verify(String password, String storedHash) {
        if (password == null || storedHash == null) {
            return false;
        }

        try {
            // 1. Kiem tra dinh dang moi (PBKDF2)
            if (storedHash.startsWith("pbkdf2$")) {
                String[] parts = storedHash.split("\\$");
                if (parts.length != 4) return false;
                
                int iterations = Integer.parseInt(parts[1]);
                byte[] salt = Base64.getDecoder().decode(parts[2]);
                byte[] expected = Base64.getDecoder().decode(parts[3]);
                
                byte[] actual = pbkdf2(password, salt, iterations);
                return MessageDigest.isEqual(expected, actual);
            }

            // 2. Kiem tra dinh dang cu (SHA-256 legacy: saltHex$digestHex)
            int sep = storedHash.indexOf('$');
            if (sep > 0 && sep < storedHash.length() - 1) {
                String saltHex = storedHash.substring(0, sep);
                String expectedHex = storedHash.substring(sep + 1);
                String actualHex = sha256Hex(saltHex + password);
                return MessageDigest.isEqual(
                        expectedHex.getBytes(StandardCharsets.UTF_8),
                        actualHex.getBytes(StandardCharsets.UTF_8)
                );
            }
        } catch (Exception e) {
            // Hash sai cau truc -> tra ve false, khong lam crash chuong trinh
            return false; 
        }
        return false;
    }

    private static byte[] pbkdf2(String password, byte[] salt) {
        return pbkdf2(password, salt, ITERATIONS);
    }

    private static byte[] pbkdf2(String password, byte[] salt, int iterations) {
        try {
            PBEKeySpec spec = new PBEKeySpec(password.toCharArray(), salt, iterations, KEY_LENGTH);
            try {
                return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
                        .generateSecret(spec)
                        .getEncoded();
            } finally {
                spec.clearPassword();
            }
        } catch (Exception e) {
            throw new IllegalStateException("Lỗi thuật toán băm", e);
        }
    }

    private static String sha256Hex(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(md.digest(input.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new RuntimeException("Lỗi băm SHA-256", e);
        }
    }
}