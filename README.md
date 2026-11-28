# Online Auction System — Hệ thống đấu giá trực tuyến

Bài tập lớn môn **Lập trình nâng cao (UET.CS2043)** — Trường Đại học Công nghệ, ĐHQGHN.

## Giới thiệu

Nền tảng đấu giá trực tuyến (tham khảo eBay): người bán đăng sản phẩm, nhiều người mua cùng trả giá trong một khoảng thời gian, người trả giá cao nhất khi hết giờ sẽ thắng. Khi có người đặt giá mới, mọi client đang xem phiên đó đều thấy giá cập nhật ngay.

Có 3 vai trò: **Bidder** (đặt giá), **Seller** (đăng và quản lý sản phẩm), **Admin** (quản lý hệ thống).

## Kiến trúc

```mermaid
flowchart LR
    A[Client JavaFX] -->|Socket JSON| B[Server]
    B --> C[Dữ liệu]
```

### Sơ đồ lớp chi tiết — Vai C & Tầng Server (TCP Socket, Giao thức & Lưu trữ)

![Sơ đồ lớp chi tiết Vai C](docs/diagrams/03-vai-C-server.png)

* **Nối từ sơ đồ tổng (`BDN7.drawio.png` trên nhánh `main`):** Mở rộng cụm Server (`ServerMain`, `AuctionServer`, `AuctionApplication`, `UserService`, `FileStore`), nhận kết nối TCP/JSON từ `AuctionConnection` (Vai D) và thao tác trên `User` / `Auction` (Vai A, B).
* **Phạm vi chính:** `AuctionServer.Session` (mỗi client 1 hàng đợi ghi `BlockingQueue`), khung gói tin JSON Lines (`Message`, `JsonLines`, `MessageType`), băm mật khẩu PBKDF2 (`PasswordHasher`), `ApiException` và lưu trữ trạng thái qua `FileStore` (`FileStore.State`).
* File nguồn vẽ bằng draw.io: [`docs/diagrams/03-vai-C-server.drawio`](docs/diagrams/03-vai-C-server.drawio) · Sơ đồ tổng quan hệ thống: [`BDN7.drawio.png`](BDN7.drawio.png).

## Công nghệ

Java 21 · JavaFX 21 · Maven (module `common`, `server`, `client`) · JUnit 5 · GitHub Actions

## Cách chạy

Yêu cầu JDK 21 và Maven 3.8.7+.

```bash
mvn clean install -DskipTests   # build
mvn test                        # chạy test
cd client && mvn javafx:run     # chạy Client
```
