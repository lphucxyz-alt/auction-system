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

![Sơ đồ lớp](BDN7.drawio.png)

## Công nghệ & Chất lượng mã nguồn

* **Ngôn ngữ & Nền tảng:** Java 21 · JavaFX 21
* **Quản lý build:** Maven multi-module (`common`, `server`, `client`, `integration-tests`)
* **Kiểm thử & Độ phủ (Coverage):** JUnit 5 · OpenJFX Monocle (Headless GUI test) · JaCoCo Aggregate (`>= 60%`)
* **Quy chuẩn mã nguồn:** Google Java Style Guide (Maven Checkstyle Plugin)
* **Tài liệu giao thức:** [docs/protocol.md](docs/protocol.md)
* **Tích hợp liên tục (CI/CD):** GitHub Actions tự động build, chạy test Headless, kiểm tra ngưỡng độ phủ và lưu trữ báo cáo/ảnh chụp màn hình.

## Cách chạy và kiểm thử

Yêu cầu **JDK 21** và **Maven 3.8.7+**.

```bash
# 1. Build toàn bộ dự án
mvn clean install -DskipTests

# 2. Chạy toàn bộ Unit Tests, Integration Tests (Headless Monocle) và JaCoCo Aggregate
mvn -B -ntp clean verify

# 3. Kiểm tra ngưỡng độ phủ tổng hợp (>= 60%)
python3 scripts/check_coverage.py

# Xem báo cáo độ phủ JaCoCo tổng hợp:
# integration-tests/target/site/jacoco-aggregate/index.html

# 4. Chạy Server & giao diện Client (JavaFX)
mvn -f server/pom.xml exec:java -Dexec.mainClass="com.auction.server.ServerMain"
mvn -f client/pom.xml -Dauction.host=127.0.0.1 -Dauction.port=5000 javafx:run
```
