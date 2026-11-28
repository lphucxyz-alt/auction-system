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

### Sơ đồ lớp chi tiết — Vai A (Domain Model, Factory, Singleton & Views)

![Sơ đồ lớp chi tiết Vai A](docs/diagrams/01-vai-A-domain.png)

* **Nối từ sơ đồ tổng (`BDN7.drawio.png` trên nhánh `main`):** Mở rộng trực tiếp từ nhánh `Entity` -> `User` / `Item` và `AuctionManager` (các ô được đánh dấu `...` ở sơ đồ tổng).
* **Phạm vi chính:** Cây kế thừa `Entity` (`Serializable`) -> `User` (`Bidder`, `Seller`, `Admin`) và `Item` (`Electronics`, `Art`, `Vehicle`), `ItemFactory`, Singleton `AuctionManager`, cùng `UserView`/`ItemView` (ẩn `passwordHash`) và `Money`.
* File nguồn vẽ bằng draw.io: [`docs/diagrams/01-vai-A-domain.drawio`](docs/diagrams/01-vai-A-domain.drawio) · Sơ đồ tổng quan hệ thống: [`BDN7.drawio.png`](BDN7.drawio.png).

## Công nghệ

Java 21 · JavaFX 21 · Maven (module `common`, `server`, `client`) · JUnit 5 · GitHub Actions

## Cách chạy

Yêu cầu JDK 21 và Maven 3.8.7+.

```bash
mvn clean install -DskipTests   # build
mvn test                        # chạy test
cd client && mvn javafx:run     # chạy Client
```
