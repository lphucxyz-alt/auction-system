# Online Auction System — Hệ thống đấu giá trực tuyến

Bài tập lớn môn **Lập trình nâng cao (UET.CS2043)** — Trường Đại học Công nghệ, ĐHQGHN.

## Giới thiệu

Nền tảng đấu giá trực tuyến (tham khảo eBay): người bán đăng sản phẩm, nhiều người mua cùng trả giá trong một khoảng thời gian, người trả giá cao nhất khi hết giờ sẽ thắng. Khi có người đặt giá mới, mọi client đang xem phiên đó đều thấy giá cập nhật ngay.

Có 3 vai trò: **Bidder** (đặt giá), **Seller** (đăng và quản lý sản phẩm), **Admin** (quản lý hệ thống).

## Kiến trúc

```mermaid
flowchart LR
    Client["Client<br/>JavaFX + FXML (MVC)"] <-->|"Socket, JSON"| Server["Server<br/>Controller, Model, DAO"]
    Server --> DB[("Dữ liệu")]
```

![Sơ đồ lớp](BDN7.drawio.png)

## Công nghệ

Java 21 · JavaFX 21 · Maven (module `common`, `server`, `client`) · JUnit 5 · GitHub Actions

## Cách chạy

Yêu cầu JDK 21 và Maven 3.9+.

```bash
mvn clean install -DskipTests   # build
mvn test                        # chạy test
cd client && mvn javafx:run     # chạy Client
```
