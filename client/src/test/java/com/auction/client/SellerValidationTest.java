package com.auction.client;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SellerValidationTest {

    @Test
    @DisplayName("Tên sản phẩm rỗng hoặc null phải ném ngoại lệ")
    void testEmptyOrNullName() {
        assertThrows(IllegalArgumentException.class, () -> SellerController.validateInput(null, "100000"));
        assertThrows(IllegalArgumentException.class, () -> SellerController.validateInput("", "100000"));
        assertThrows(IllegalArgumentException.class, () -> SellerController.validateInput("   ", "100000"));
    }

    @Test
    @DisplayName("Tên sản phẩm vượt quá 120 ký tự phải ném ngoại lệ")
    void testTooLongName() {
        String longName = "a".repeat(121);
        assertThrows(IllegalArgumentException.class, () -> SellerController.validateInput(longName, "100000"));
    }

    @Test
    @DisplayName("Giá khởi điểm không hợp lệ hoặc <= 0 phải ném ngoại lệ")
    void testInvalidStartingPrice() {
        assertThrows(IllegalArgumentException.class, () -> SellerController.validateInput("Laptop", null));
        assertThrows(IllegalArgumentException.class, () -> SellerController.validateInput("Laptop", ""));
        assertThrows(IllegalArgumentException.class, () -> SellerController.validateInput("Laptop", "abc"));
        assertThrows(IllegalArgumentException.class, () -> SellerController.validateInput("Laptop", "0"));
        assertThrows(IllegalArgumentException.class, () -> SellerController.validateInput("Laptop", "-50000"));
    }

    @Test
    @DisplayName("Giá khởi điểm vượt quá 10^15 VNĐ phải ném ngoại lệ")
    void testPriceExceedsMaxVnd() {
        assertThrows(IllegalArgumentException.class, () -> SellerController.validateInput("Laptop", "1000000000000001"));
    }

    @Test
    @DisplayName("Dữ liệu hợp lệ không ném ngoại lệ")
    void testValidInput() {
        assertDoesNotThrow(() -> SellerController.validateInput("Bức tranh Đông Hồ", "500000"));
        assertDoesNotThrow(() -> SellerController.validateInput("Xe VinFast VF8", "850000000"));
    }
}
