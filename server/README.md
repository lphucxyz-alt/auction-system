# Module `server/` — TCP Socket Server, Giao thức JSON Lines, Service & Lưu trữ

Module `server` (`com.auction.server.*`) đảm nhiệm máy chủ TCP đa luồng, giao thức truyền thông JSON Lines, quản lý người dùng với mật khẩu băm PBKDF2 và lưu trữ trạng thái nguyên tử (**Vai C** cùng tầng điều phối nghiệp vụ `AuctionApplication` của **Vai B**).

> Xem sơ đồ tổng quan nối 3 module tại [`README.md` gốc](../README.md#32-sơ-đồ-lớp-thiết-kế).

---

## 1. Biểu đồ lớp chi tiết — Vai C & Tầng Application

![Biểu đồ lớp chi tiết Vai C & Server](../docs/diagrams/03-vai-C-server.png)

* **File nguồn chỉnh sửa (draw.io):** [`docs/diagrams/03-vai-C-server.drawio`](../docs/diagrams/03-vai-C-server.drawio)

---

## 2. Cấu trúc các lớp trọng tâm (Tuần 6–11)

### 2.1. Tầng Mạng & Giao thức (`server.network` & `protocol`)
* **`ServerMain`:** Điểm khởi chạy máy chủ (`main(String[])`), đọc cấu hình `host` / `port` / `data`, khởi tạo `AuctionApplication` và chạy `AuctionServer`.
* **`AuctionServer` & `AuctionServer.Session`:**
  * Chấp nhận kết nối TCP trên `ServerSocket`, xử lý song song bằng `ExecutorService` và quét hạn phiên định kỳ bằng `ScheduledExecutorService` (`tick()`).
  * Mỗi `Session` duy trì hàng đợi xuất có giới hạn (`BlockingQueue<byte[]>`) tách biệt luồng đọc/ghi và hỗ trợ ngắt kết nối an toàn (`kick(reason)`) khi có phiên mới đăng nhập trùng tài khoản hoặc client đọc chậm.
* **`Message`, `JsonLines`, `MessageType`:** Chuẩn hóa khung thông điệp 1 dòng JSON (`MAX_FRAME_BYTES`) cho các lệnh `LOGIN`, `REGISTER`, `PLACE_BID`, `SUBSCRIBE` và sự kiện đẩy realtime `NEW_BID`, `AUCTION_FINISHED`, `KICKED_OUT`.

### 2.2. Tầng Nghiệp vụ, Bảo mật & Lưu trữ (`server.service` & `dao`)
* **`AuctionApplication`:** Điều phối toàn bộ yêu cầu nghiệp vụ (`register`, `login`, `execute`, `tick`), kiểm tra phân quyền vai trò (`BIDDER` / `SELLER` / `ADMIN`), phát sự kiện cho `AuctionServer` qua `addObserver(...)` và ánh xạ lỗi nghiệp vụ sang `ApiException` (kèm mã lỗi chuẩn).
* **`UserService` & `PasswordHasher`:** Quản lý đăng ký / đăng nhập tài khoản; băm mật khẩu bằng **PBKDF2WithHmacSHA256** (`ITERATIONS = 120000` + salt ngẫu nhiên) và xác thực thời gian cố định.
* **`FileStore` & `FileStore.State`:** Khóa thư mục dữ liệu bằng `FileLock` (`server.lock`), kiểm soát lớp hợp lệ khi đọc bằng `ObjectInputFilter`, ghi ra tệp tạm kèm `fsync` rồi hoán đổi nguyên tử vào `auction-state.bin`.

---

## 3. Cách cập nhật sơ đồ khi thêm lớp mới

1. Mở [`docs/diagrams/03-vai-C-server.drawio`](../docs/diagrams/03-vai-C-server.drawio) bằng [app.diagrams.net](https://app.diagrams.net/).
2. Cập nhật các lớp/quan hệ mới và xuất lại `docs/diagrams/03-vai-C-server.png` với nền trắng (`#FFFFFF`).
