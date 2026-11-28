# Online Auction System — Hệ thống đấu giá trực tuyến

Bài tập lớn môn **Lập trình nâng cao (UET.CS2043)** — Trường Đại học Công nghệ, ĐHQGHN.

## Giới thiệu

Nền tảng đấu giá trực tuyến (tham khảo eBay): người bán đăng sản phẩm, nhiều người mua cùng trả giá trong một khoảng thời gian, người trả giá cao nhất khi hết giờ sẽ thắng. Khi có người đặt giá mới, mọi client đang xem phiên đó đều thấy giá cập nhật ngay.

Hệ thống hỗ trợ 3 vai trò người dùng:
* **Bidder**: Tham gia đặt giá trực tuyến, theo dõi biến động giá.
* **Seller**: Đăng sản phẩm, thiết lập giá khởi điểm và quản lý phiên đấu giá.
* **Admin**: Quản trị hệ thống, theo dõi và hủy các phiên vi phạm.

## Kiến trúc

```mermaid
flowchart LR
    A[Client JavaFX] -->|Socket JSON| B[Server]
    B --> C[Dữ liệu]
```

### Sơ đồ lớp chi tiết — Vai D & E (Client JavaFX MVC & Kết nối Socket)

![Sơ đồ lớp chi tiết Vai D và E](docs/diagrams/04-vai-DE-client.png)

* **Nối từ sơ đồ tổng (`BDN7.drawio.png` trên nhánh `main`):** Mở rộng cụm Client JavaFX (`App`, các `Controller`, `AuctionConnection`), gửi/nhận TCP/JSON sang `AuctionServer` (Vai C) và tách riêng hoàn toàn khỏi module `server`.
* **Phạm vi chính:** Điều hướng màn hình từ `App` sang `LoginController`, `MainController`, `SellerController`, `AdminController`; bảng dữ liệu `AuctionRow / ViewModel`, hộp thoại `UiAlerts`, kết nối nền `AuctionConnection` và bộ giao thức `client.protocol` (`Message`, `JsonLines`, `MessageType`, `ErrorCode`).
* File nguồn vẽ bằng draw.io: [`docs/diagrams/04-vai-DE-client.drawio`](docs/diagrams/04-vai-DE-client.drawio) · Sơ đồ tổng quan hệ thống: [`BDN7.drawio.png`](BDN7.drawio.png).

## Công nghệ & Chất lượng mã nguồn

* **Ngôn ngữ & Nền tảng:** Java 21 · JavaFX 21
* **Quản lý build:** Maven multi-module (`common`, `server`, `client`)
* **Kiểm thử & Độ phủ (Coverage):** JUnit 5 · JaCoCo Maven Plugin
* **Quy chuẩn mã nguồn:** Google Java Style Guide (Maven Checkstyle Plugin)
* **Tích hợp liên tục (CI/CD):** GitHub Actions tự động build, verify và lưu trữ báo cáo kiểm thử.

## Cách chạy và kiểm thử

Yêu cầu **JDK 21** và **Maven 3.8.7+**.

```bash
# 1. Build toàn bộ dự án
mvn clean install -DskipTests

# 2. Chạy toàn bộ Unit Tests và sinh báo cáo JaCoCo Code Coverage
mvn clean verify

# Xem báo cáo độ phủ JaCoCo:
# common/target/site/jacoco/index.html
# server/target/site/jacoco/index.html
# client/target/site/jacoco/index.html

# 3. Chạy giao diện Client (JavaFX)
cd client && mvn javafx:run
```
