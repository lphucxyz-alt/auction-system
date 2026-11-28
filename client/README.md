# Module `client/` — Ứng dụng JavaFX MVC & Kết nối Socket

Module `client` (`com.auction.client.*`) xây dựng giao diện người dùng desktop bằng **JavaFX 21 (FXML + MVC)** và lớp kết nối TCP phía máy khách (**Vai D & Vai E**). Module được tách biệt hoàn toàn khỏi `server/` (không import `FileStore`, DAO hay thông tin nhạy cảm phía server).

> Xem sơ đồ tổng quan nối 3 module tại [`README.md` gốc](../README.md#32-sơ-đồ-lớp-thiết-kế).

---

## 1. Biểu đồ lớp chi tiết — Vai D & E: JavaFX MVC & Kết nối Socket

![Biểu đồ lớp chi tiết Vai D và E](../docs/diagrams/04-vai-DE-client.png)

* **File nguồn chỉnh sửa (draw.io):** [`docs/diagrams/04-vai-DE-client.drawio`](../docs/diagrams/04-vai-DE-client.drawio)

---

## 2. Cấu trúc các lớp trọng tâm (Tuần 6–11)

### 2.1. Tầng Giao diện MVC (`com.auction.client`)
* **`App`:** Lớp khởi chạy `Application` của JavaFX, giữ `Stage` chính và điều hướng giữa màn hình đăng nhập (`login.fxml`) và các màn hình sau khi đăng nhập (`main.fxml`, `seller.fxml`, `admin.fxml`).
* **`LoginController`:** Xử lý cấu hình `host`/`port`, đăng nhập (`login()`), đăng ký tài khoản `BIDDER` (`register()`) và chọn nhanh tài khoản demo (`chooseDemo()`).
* **`MainController`:** Màn hình đấu giá chính cho `BIDDER` — hiển thị bảng phiên (`TableView<AuctionRow>`), bảng lịch sử giá, gửi lệnh đặt giá (`bid()`), làm mới (`refresh()`) và nhận sự kiện realtime từ server (`onEvent`, `onDisconnect`) với mọi cập nhật giao diện bọc trong **`Platform.runLater(...)`**.
* **`SellerController`:** Màn hình đăng bán sản phẩm mới cho `SELLER` (`validateInput(...)`, `buildPayload()`).
* **`AdminController`:** Màn hình giám sát toàn hệ thống cho `ADMIN` (`handleRefresh()`, `handleCancelAuction()`).
* **`AuctionRow / ViewModel`:** Mô hình dữ liệu trung gian hiển thị trên bảng JavaFX, hỗ trợ trộn snapshot mới (`mergeSnapshot(json)`) dựa trên `version` để không bị ghi đè ngược trạng thái cũ.
* **`UiAlerts`:** Tiện ích hiển thị hộp thoại thông báo và xác nhận thống nhất (`show(...)`, `confirm(...)`).

### 2.2. Tầng Mạng & Giao thức phía Client (`AuctionConnection` & `client.protocol`)
* **`AuctionConnection`:** Quản lý `Socket`, bản đồ yêu cầu đang chờ (`pending : Map<String, Future>`) và luồng đọc nền (`reader : Thread`) để tách hoàn toàn I/O mạng khỏi JavaFX Application Thread.
* **`client.protocol` (`Message`, `JsonLines`, `MessageType`, `ErrorCode`):** Đóng gói/giải mã khung thông điệp JSON Lines tương thích với `docs/protocol.md`, giữ ranh giới sạch giữa `client/` và `server/`.

---

## 3. Cách cập nhật sơ đồ khi thêm lớp mới

1. Mở [`docs/diagrams/04-vai-DE-client.drawio`](../docs/diagrams/04-vai-DE-client.drawio) bằng [app.diagrams.net](https://app.diagrams.net/).
2. Bổ sung lớp mới (ví dụ khi lên Tuần 13–14 thêm biểu đồ lịch sử giá hoặc Auto-bid) và xuất lại `docs/diagrams/04-vai-DE-client.png` với nền trắng (`#FFFFFF`).
