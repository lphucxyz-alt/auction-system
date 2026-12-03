package com.auction.client;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Unit tests for Seller form input validation and boundary checks. */
class SellerValidationTest {

  @Test
  @DisplayName("Tên sản phẩm rỗng hoặc null phải ném ngoại lệ")
  void testEmptyOrNullName() {
    assertThrows(
        IllegalArgumentException.class, () -> SellerController.validateInput(null, "100000"));
    assertThrows(
        IllegalArgumentException.class, () -> SellerController.validateInput("", "100000"));
    assertThrows(
        IllegalArgumentException.class, () -> SellerController.validateInput("   ", "100000"));
  }

  @Test
  @DisplayName("Tên sản phẩm vượt quá 120 ký tự phải ném ngoại lệ")
  void testTooLongName() {
    String longName = "a".repeat(121);
    assertThrows(
        IllegalArgumentException.class, () -> SellerController.validateInput(longName, "100000"));
  }

  @Test
  @DisplayName("Giá khởi điểm không hợp lệ, số thập phân hoặc <= 0 phải ném ngoại lệ")
  void testInvalidStartingPrice() {
    assertThrows(
        IllegalArgumentException.class, () -> SellerController.validateInput("Laptop", null));
    assertThrows(
        IllegalArgumentException.class, () -> SellerController.validateInput("Laptop", ""));
    assertThrows(
        IllegalArgumentException.class, () -> SellerController.validateInput("Laptop", "abc"));
    assertThrows(
        IllegalArgumentException.class, () -> SellerController.validateInput("Laptop", "1000.5"));
    assertThrows(
        IllegalArgumentException.class, () -> SellerController.validateInput("Laptop", "1e5"));
    assertThrows(
        IllegalArgumentException.class, () -> SellerController.validateInput("Laptop", "0"));
    assertThrows(
        IllegalArgumentException.class, () -> SellerController.validateInput("Laptop", "-50000"));
  }

  @Test
  @DisplayName("Giá khởi điểm chạm hoặc vượt 10^15 VNĐ phải ném ngoại lệ")
  void testPriceExceedsMaxStartingVnd() {
    assertThrows(
        IllegalArgumentException.class,
        () -> SellerController.validateInput("Laptop", "1000000000000000"));
    assertThrows(
        IllegalArgumentException.class,
        () -> SellerController.validateInput("Laptop", "1000000000000001"));
  }

  @Test
  @DisplayName("Mô tả vượt quá 4000 ký tự phải ném ngoại lệ")
  void testDescriptionLimit() {
    assertDoesNotThrow(() -> SellerController.validateDescription(null));
    assertDoesNotThrow(() -> SellerController.validateDescription("a".repeat(4000)));
    assertThrows(
        IllegalArgumentException.class,
        () -> SellerController.validateDescription("a".repeat(4001)));
  }

  @Test
  @DisplayName("Dữ liệu hợp lệ và biên hợp lệ không ném ngoại lệ")
  void testValidInput() {
    assertDoesNotThrow(() -> SellerController.validateInput("Bức tranh Đông Hồ", "1"));
    assertDoesNotThrow(() -> SellerController.validateInput("Bức tranh Đông Hồ", "500000"));
    assertDoesNotThrow(() -> SellerController.validateInput("Xe VinFast VF8", "850000000"));
    assertDoesNotThrow(
        () -> SellerController.validateInput("a".repeat(120), "999999999999999"));
  }
}
