package com.auction.common.util;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

/** PBKDF2 password hashing and verification. */
public class PasswordHasher {
  private static final int SALT_LENGTH = 16;
  private static final int ITERATIONS = 120_000;
  private static final int KEY_LENGTH = 256;
  private static final SecureRandom RANDOM = new SecureRandom();

  /** Hashes a password with a fresh salt. */
  public static String hash(String password) {
    if (password == null) {
      throw new IllegalArgumentException("Mật khẩu không được null");
    }
    byte[] salt = new byte[SALT_LENGTH];
    RANDOM.nextBytes(salt);

    String saltBase64 = Base64.getEncoder().encodeToString(salt);
    String hashBase64 = Base64.getEncoder().encodeToString(pbkdf2(password, salt, ITERATIONS));

    // Lưu salt cùng kết quả để kiểm tra lại khi đăng nhập.
    return "pbkdf2$" + ITERATIONS + "$" + saltBase64 + "$" + hashBase64;
  }

  /** Verifies a password against its stored hash. */
  public static boolean verify(String password, String storedHash) {
    if (password == null || storedHash == null) {
      return false;
    }

    try {
      if (storedHash.startsWith("pbkdf2$")) {
        String[] parts = storedHash.split("\\$");
        if (parts.length != 4) {
          return false;
        }

        int iterations = Integer.parseInt(parts[1]);
        byte[] salt = Base64.getDecoder().decode(parts[2]);
        byte[] expected = Base64.getDecoder().decode(parts[3]);

        byte[] actual = pbkdf2(password, salt, iterations);
        return MessageDigest.isEqual(expected, actual);
      }

      // Tài khoản cũ dùng định dạng saltHex$digestHex.
      int sep = storedHash.indexOf('$');
      if (sep > 0 && sep < storedHash.length() - 1) {
        String saltHex = storedHash.substring(0, sep);
        String expectedHex = storedHash.substring(sep + 1);
        String actualHex = sha256Hex(saltHex + password);
        return MessageDigest.isEqual(
            expectedHex.getBytes(StandardCharsets.UTF_8),
            actualHex.getBytes(StandardCharsets.UTF_8));
      }
    } catch (IllegalArgumentException e) {
      return false;
    }
    return false;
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
    } catch (GeneralSecurityException e) {
      throw new IllegalStateException("Lỗi thuật toán băm", e);
    }
  }

  private static String sha256Hex(String input) {
    try {
      MessageDigest md = MessageDigest.getInstance("SHA-256");
      return HexFormat.of().formatHex(md.digest(input.getBytes(StandardCharsets.UTF_8)));
    } catch (GeneralSecurityException e) {
      throw new RuntimeException("Lỗi băm SHA-256", e);
    }
  }
}
