# BÁO CÁO NHIỆM VỤ CẦN SỬA TUẦN 8 (DÀNH CHO VAI A, B, D)
**Dự án:** Online Auction System (Hệ thống đấu giá trực tuyến)  
**Tài liệu đối chiếu:** Hợp đồng chung Tuần 8 (`W8REF2`) & Repo mẫu dự phòng (`auction-system`)  
**Mục tiêu:** Đồng bộ hóa logic giữa các module trước khi bước vào tích hợp Socket Tuần 9–10.

---

## 1. VAI A: Domain Model & Pattern (Nhánh `feature/domain-model`)

###  Hiện trạng & Vấn đề:
* Hệ thống hiện tại đang xử lý tiền tệ rải rác bằng `double`, chưa có cơ chế kiểm tra trần tiền và số nguyên VND.
* Trạng thái phiên đấu giá (`AuctionStatus`) chưa có hàm kiểm tra tính hợp lệ của chu trình chuyển trạng thái, dẫn đến việc các hàm trong `Auction` (Vai B) phải tự `if-else` thủ công.

###  Các việc cụ thể cần làm:

#### 1. Tạo mới lớp tiện ích tiền tệ `Money.java`
* **Đường dẫn:** `common/src/main/java/com/auction/common/util/Money.java`
* **Nội dung code cần triển khai:**
```java
package com.auction.common.util;

public final class Money {
    public static final long MAX_VND = 1_000_000_000_000_000L; // 10^15 VND

    private Money() {}

    /**
     * Parse chuỗi VND thành số nguyên hợp lệ (1 .. 10^15).
     * Không chấp nhận số thập phân hoặc ký tự lạ.
     */
    public static long parseVnd(String text) {
        if (text == null || text.trim().isEmpty()) {
            throw new IllegalArgumentException("Số tiền không được để trống!");
        }
        try {
            long val = Long.parseLong(text.trim());
            if (val <= 0 || val > MAX_VND) {
                throw new IllegalArgumentException("Số tiền phải nằm trong khoảng 1 đến 1.000.000.000.000.000 VNĐ!");
            }
            return val;
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Số tiền không hợp lệ, phải là số nguyên: " + text);
        }
    }

    /**
     * Kiểm tra giá trị double có phải là số nguyên VND hợp lệ trong khoảng 1 .. 10^15 hay không.
     */
    public static void requireValidVnd(double value) {
        if (!Double.isFinite(value) || value <= 0 || value > MAX_VND || value != Math.rint(value)) {
            throw new IllegalArgumentException("Số tiền phải là số nguyên dương hợp lệ và không vượt quá 10^15 VNĐ!");
        }
    }
}
```

#### 2. Thêm phương thức kiểm tra chu trình trạng thái vào `AuctionStatus.java`
* **Đường dẫn:** `common/src/main/java/com/auction/common/model/AuctionStatus.java`
* **Bổ sung phương thức:**
```java
public boolean canTransitionTo(AuctionStatus next) {
    if (next == null) return false;
    return switch (this) {
        case OPEN -> (next == RUNNING || next == CANCELED);
        case RUNNING -> (next == FINISHED || next == CANCELED);
        case FINISHED -> (next == PAID || next == CANCELED);
        case PAID, CANCELED -> false; // Trạng thái kết thúc, không được chuyển tiếp
    };
}
```

#### 3. Viết Unit Test kiểm thử
* Tạo `common/src/test/java/com/auction/common/util/MoneyTest.java` (test parse số âm, chuỗi chữ, số quá lớn, số hợp lệ).
* Bổ sung test kiểm tra các cặp trạng thái trong `AuctionStatusTest.java`.

---

## 2. VAI B: Phiên đấu giá & Concurrency (Nhánh `feature/auction-model`)

###  Hiện trạng & Vấn đề:
* Lớp `Auction.java` kiểm tra trạng thái thủ công, chưa sử dụng bảng `canTransitionTo` của Vai A.
* Hàm `start()` chưa kiểm tra thời gian thực (`now` phải nằm giữa `startTime` và `endTime`).
* Hàm `markPaid()` chưa kiểm tra điều kiện phải có người thắng (`winner != null`).
* Khi task `autoCloseScheduler` kích hoạt muộn trên phiên đã hủy (`CANCELED`) hoặc đã đóng, hàm `finish()` có thể làm sai trạng thái nếu thiếu cơ chế `no-op` (bỏ qua nếu đã xong).

###  Các việc cụ thể cần làm trên `Auction.java`:
* **Đường dẫn:** `common/src/main/java/com/auction/common/model/Auction.java`

#### 1. Áp dụng `canTransitionTo` và kiểm tra thời gian khi `start()`
```java
public void start() {
    lock.lock();
    try {
        if (!this.status.canTransitionTo(AuctionStatus.RUNNING)) {
            throw new IllegalStateException("Không thể chuyển sang RUNNING từ trạng thái: " + this.status);
        }
        LocalDateTime now = LocalDateTime.now();
        if (now.isBefore(startTime)) {
            throw new IllegalStateException("Chưa đến thời gian bắt đầu phiên đấu giá: " + startTime);
        }
        if (!now.isBefore(endTime)) {
            throw new IllegalStateException("Phiên đấu giá đã quá hạn thời gian kết thúc: " + endTime);
        }
        this.status = AuctionStatus.RUNNING;
        scheduleAutoCloseLocked();
    } finally {
        lock.unlock();
    }
}
```

#### 2. Cơ chế No-op cho `finish()` và ràng buộc `markPaid()`
```java
private void finishInternal() {
    // No-op an toàn nếu phiên đã kết thúc/hủy từ trước
    if (this.status == AuctionStatus.FINISHED || this.status == AuctionStatus.PAID || this.status == AuctionStatus.CANCELED) {
        return;
    }
    if (!this.status.canTransitionTo(AuctionStatus.FINISHED)) {
        throw new IllegalStateException("Không thể kết thúc phiên ở trạng thái: " + this.status);
    }
    this.status = AuctionStatus.FINISHED;
    this.winner = this.currentLeader;
}

public void markPaid() {
    lock.lock();
    try {
        if (!this.status.canTransitionTo(AuctionStatus.PAID)) {
            throw new IllegalStateException("Chỉ có thể thanh toán khi phiên ở trạng thái FINISHED");
        }
        if (this.winner == null) {
            throw new IllegalStateException("Không thể xác nhận thanh toán cho phiên không có người thắng!");
        }
        this.status = AuctionStatus.PAID;
    } finally {
        lock.unlock();
    }
}

public void cancel() {
    lock.lock();
    try {
        if (this.status == AuctionStatus.CANCELED) {
            return; // No-op
        }
        if (!this.status.canTransitionTo(AuctionStatus.CANCELED)) {
            throw new IllegalStateException("Không thể hủy phiên đã thanh toán!");
        }
        this.status = AuctionStatus.CANCELED;
    } finally {
        lock.unlock();
    }
}
```

#### 3. Sử dụng `Money.requireValidVnd` trong `placeBid()`
* Trong hàm `placeBid(Bidder bidder, double amount)`:
```java
// Gọi kiểm tra tiền tệ của Vai A
Money.requireValidVnd(amount);
```

---

## 3. VAI D: Giao diện Client & Mock Service (Nhánh `feature/client-detail-ui`)

###  Hiện trạng & Vấn đề:
* **Dữ liệu phân mảnh:** Hiện tại `MainController` tự tạo 1 mảng mock riêng, `SellerController` (của vai E) giữ 1 mảng riêng, `AdminController` giữ 1 mảng riêng. Khi người bán thêm sản phẩm thì màn hình người mua không thấy sản phẩm đó.
* **Lỗi điều hướng phân quyền (Bug nghiêm trọng trong `LoginController`):** Khi tài khoản `admin` đăng nhập, code hiện tại chỉ rẽ nhánh `SELLER ? "seller.fxml" : "main.fxml"`, khiến tài khoản ADMIN bị nhảy vào màn hình Bidder thay vì màn hình `admin.fxml`!
* **Chưa có `ClientSession`:** Hệ thống chưa lưu thông tin tài khoản đang đăng nhập, dẫn đến các màn hình không biết ai đang thực hiện đặt giá hay đăng sản phẩm.

###  Các việc cụ thể cần làm:

#### 1. Sửa lỗi điều hướng 3 vai trò trong `LoginController.java`
* **Đường dẫn:** `client/src/main/java/com/auction/client/LoginController.java`
* **Đổi đoạn xử lý FXML:**
```java
// Thay vì chỉ check SELLER, cần chuyển đúng 3 vai trò:
String fxml = switch (user.role()) {
    case SELLER -> "seller.fxml";
    case ADMIN  -> "admin.fxml";
    case BIDDER -> "main.fxml";
};

String title = switch (user.role()) {
    case SELLER -> "Online Auction System - Quản lý sản phẩm (Seller)";
    case ADMIN  -> "Online Auction System - Bảng điều khiển hệ thống (Admin)";
    case BIDDER -> "Online Auction System - Danh sách đấu giá (" + user.username() + ")";
};
```

#### 2. Tạo lớp quản lý phiên làm việc `ClientSession.java`
* **Đường dẫn:** `client/src/main/java/com/auction/client/ClientSession.java`
* **Nội dung:**
```java
package com.auction.client;

public final class ClientSession {
    private static LocalAuthStorage.StoredAccount currentAccount;

    private ClientSession() {}

    public static void login(LocalAuthStorage.StoredAccount account) {
        currentAccount = account;
    }

    public static LocalAuthStorage.StoredAccount getCurrentAccount() {
        return currentAccount;
    }

    public static void logout() {
        currentAccount = null;
    }
}
```
*(Trong `LoginController.java`, sau khi `LocalAuthStorage.login` thành công thì gọi ngay `ClientSession.login(user);`)*.

#### 3. Tạo kho dịch vụ dùng chung `MockAuctionService.java`
* **Đường dẫn:** `client/src/main/java/com/auction/client/MockAuctionService.java`
* Cung cấp singleton `shared()` quản lý danh sách `ObservableList<AuctionViewModel>` dùng chung cho cả `MainController`, `SellerController` và `AdminController`.
* Cung cấp các phương thức: `addItem(...)`, `removeItem(...)`, `placeBid(...)`.

---

## TỔNG KẾT BÀN GIAO & THỨ TỰ THỰC HIỆN
1. **Vai A** hoàn thành `Money.java` và `AuctionStatus.canTransitionTo` trước.
2. **Vai B** lấy code của Vai A để chuẩn hóa `Auction.java` (ràng buộc trạng thái, thời gian và tiền).
3. **Vai D** sửa `LoginController` (chuyển hướng sang `admin.fxml`) và hoàn thiện `ClientSession` + `MockAuctionService`.
4. **Vai E (Lead DevOps - Phuc)** đã hoàn thiện xong phần hạ tầng: `UiAlerts`, `AdminController`, `admin.fxml`, validate Seller, JaCoCo Coverage và CI/CD.
