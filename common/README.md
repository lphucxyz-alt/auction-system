# Module `common/` — Domain Model, Lõi Đấu giá & Tiện ích dùng chung

Module `common` (`com.auction.common.*`) chứa toàn bộ mô hình miền nghiệp vụ (**Vai A**) và lõi xử lý phiên đấu giá đa luồng (**Vai B**), được dùng chung mà không phụ thuộc vào JavaFX hay tầng TCP Socket.

> Xem sơ đồ tổng quan nối 3 module tại [`README.md` gốc](../README.md#32-sơ-đồ-lớp-thiết-kế).

---

## 1. Biểu đồ lớp chi tiết — Vai A: Domain Model, Factory, Singleton & Views

![Biểu đồ lớp chi tiết Vai A](../docs/diagrams/01-vai-A-domain.png)

* **File nguồn chỉnh sửa (draw.io):** [`docs/diagrams/01-vai-A-domain.drawio`](../docs/diagrams/01-vai-A-domain.drawio)
* **Phạm vi thiết kế (Tuần 6–11):**
  * **Abstraction & Inheritance:** Lớp trừu tượng `Entity` (`Serializable`, sinh `UUID` bất biến) là lớp cha cho `User` (`Bidder`, `Seller`, `Admin`) và `Item` (`Electronics`, `Art`, `Vehicle`).
  * **Polymorphism:** Các lớp con của `Item` ghi đè `printInfo()` để xuất thông số riêng (`warrantyMonths`, `artist`, `mileage`).
  * **Factory Pattern:** `ItemFactory.createItem(...)` tạo tập trung đối tượng vật phẩm theo phân loại.
  * **Singleton Pattern:** `AuctionManager` dùng constructor `private` cùng `INSTANCE` / `getInstance()` quản lý danh sách `Item` và `Auction`.
  * **DTO & Validation (Tuần 8–10):** `UserView` và `ItemView` ánh xạ dữ liệu an toàn ra tầng ngoài (tuyệt đối không lộ `passwordHash`); `Money.requireValidVnd(...)` chuẩn hóa mức giá hợp lệ trong biên `MAX_VND`.

---

## 2. Biểu đồ lớp chi tiết — Vai B: Lõi Đấu giá, Đa luồng & Observer

![Biểu đồ lớp chi tiết Vai B](../docs/diagrams/02-vai-B-auction.png)

* **File nguồn chỉnh sửa (draw.io):** [`docs/diagrams/02-vai-B-auction.drawio`](../docs/diagrams/02-vai-B-auction.drawio)
* **Phạm vi thiết kế (Tuần 6–11):**
  * **Máy trạng thái (`AuctionStatus`):** Kiểm soát chuyển đổi hợp lệ giữa `OPEN → RUNNING → FINISHED → PAID` và nhánh hủy `CANCELED` thông qua `canTransitionTo(next)`.
  * **Đồng bộ đa luồng (`ReentrantLock`):** Trường `lock` được đánh dấu `{transient}` (khôi phục lại khi giải tuần tự hóa bằng `readObject`) bảo vệ miền găng khi nhiều `Bidder` gọi `placeBid(...)` đồng thời.
  * **Quan hệ Composition (`Auction` ◆→ `BidTransaction`):** Lịch sử giao dịch giá gắn liền vòng đời phiên đấu giá và chỉ xuất ra ngoài dạng danh sách bất biến (`getHistory()`).
  * **Observer Pattern ngoài khóa (`BidListener` / `AuctionObserver`):** Danh sách listener được gọi **sau khi đã `unlock()`** để tránh deadlock và cô lập ngoại lệ giữa các observer.
  * **Phân cấp ngoại lệ:** `AuctionException` tách rõ `InvalidBidException` (giá không hợp lệ) và `AuctionClosedException` (phiên chưa mở hoặc đã đóng).

---

## 3. Cách cập nhật sơ đồ khi thêm lớp mới

1. Mở file `.drawio` tương ứng tại `docs/diagrams/` trên [app.diagrams.net](https://app.diagrams.net/) hoặc ứng dụng desktop **draw.io**.
2. Chỉnh sửa lớp/thuộc tính/phương thức (giữ nền trắng `#FFFFFF`, nét tối giản, đúng ký hiệu `-`/`#`/`+`).
3. Xuất lại file `.png` (Scale `200%`, Background `#FFFFFF`) ghi đè đúng tên file trong `docs/diagrams/`.
