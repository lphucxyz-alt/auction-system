# Online Auction System — Hệ thống Đấu giá Trực tuyến

Bài tập lớn môn **Lập trình nâng cao (`UET.CS2043`)** — Trường Đại học Công nghệ, Đại học Quốc gia Hà Nội (Học kỳ II, 2025–2026).

**Giảng viên hướng dẫn:** Nguyễn Vũ Bình Dương ([@nguyenvubinhduong](https://github.com/nguyenvubinhduong))

> **Lưu ý về nhánh Git:** Nhánh `main` lưu trữ bản tích hợp ổn định; các tính năng phát triển mới hàng tuần của từng vai được gộp và kiểm thử qua nhánh **`dev`** trước khi đưa lên `main`.

---

## 1. Giới thiệu dự án

**Online Auction System** là nền tảng đấu giá trực tuyến (tham khảo mô hình *eBay Auctions*) xây dựng bằng **Java 21**, **JavaFX 21 (FXML + MVC)** và **TCP Socket (JSON Lines)** trên nền **Maven Multi-module**.

Hệ thống cho phép người bán đưa sản phẩm lên sàn theo thời gian xác định để nhiều người mua cùng cạnh tranh trả giá. Mọi quy tắc nghiệp vụ, kiểm tra mức giá và xác định người thắng cuộc được kiểm soát tập trung tại Server; mỗi phiên đấu giá dùng khóa độc lập (`ReentrantLock`) để tránh xung đột khi nhiều người đặt giá đồng thời.

---

## 2. Vai trò người dùng & Nghiệp vụ cốt lõi

### 2.1. Phân quyền 3 vai trò (`Role`)

| Vai trò | Mô tả & Chức năng chính | Giao diện FXML |
|---|---|---|
| **Bidder** (`BIDDER`) | Xem danh sách phiên đấu giá, theo dõi giá dẫn đầu và đặt giá cao hơn giá hiện tại khi phiên đang mở | `main.fxml` |
| **Seller** (`SELLER`) | Đăng sản phẩm mới (`Electronics`, `Art`, `Vehicle`), thiết lập giá khởi điểm và quản lý các phiên của mình | `seller.fxml` |
| **Admin** (`ADMIN`) | Giám sát toàn bộ các phiên đấu giá trên hệ thống và hủy phiên khi cần thiết | `admin.fxml` |

### 2.2. Vòng đời phiên đấu giá (`AuctionStatus`) & Quy tắc đặt giá

```text
OPEN  ──(start / startNow)──▶  RUNNING  ──(hết hạn / finish)──▶  FINISHED  ──(markPaid)──▶  PAID
  │                              │                                  │
  └──────────(cancel)────────────┴──────────────(cancel)────────────┴──▶  CANCELED
```

* **Trạng thái hợp lệ để đặt giá:** Chỉ cho phép đặt giá khi phiên ở trạng thái `RUNNING` và thời điểm hiện tại nằm trong khoảng `[startTime, endTime)`. Các trường hợp khác ném `AuctionClosedException`.
* **Mức giá hợp lệ:** Giá đặt mới phải **lớn hơn hẳn** (`>`) giá hiện tại (`currentPrice`) và không vượt quá trần `1_000_000_000_000_000` VNĐ (`10^15`). Giá vi phạm ném `InvalidBidException`.
* **An toàn đa luồng:** Thao tác đặt giá được đồng bộ theo từng phiên bằng `ReentrantLock`; thông báo tới các `AuctionObserver` / `BidListener` chỉ thực hiện **sau khi nhả khóa** để tránh deadlock và cô lập lỗi observer.
* **Tự động kết thúc:** Khi hết `endTime`, hệ thống tự chuyển phiên sang `FINISHED` và chốt người thắng (`winner`) là người đang dẫn đầu (`currentLeader` / `leaderId`).

---

## 3. Kiến trúc hệ thống & Thiết kế OOP

### 3.1. Kiến trúc tổng quan (Client–Server & MVC)

```mermaid
flowchart LR
    C["Client JavaFX<br/>(FXML + Controller)"] -->|TCP Socket / JSON Lines| S["AuctionServer<br/>(Session Pool)"]
    S --> A["Domain & Services<br/>(Auction, ReentrantLock, PBKDF2)"]
    A --> D["DAOs & FileStore<br/>(InMemory*Dao + auction-state.bin)"]
```

### 3.2. Sơ đồ lớp thiết kế

![Sơ đồ lớp hệ thống](BDN7.drawio.png)

### 3.3. Nguyên lý OOP & Design Patterns áp dụng

* **Abstraction & Inheritance:** Lớp cơ sở trừu tượng `Entity` (định danh bất biến `UUID`, hỗ trợ `Serializable`) được kế thừa bởi `User` (`Bidder`, `Seller`, `Admin`) và `Item` (`Electronics`, `Art`, `Vehicle`).
* **Polymorphism:** Các lớp con của `Item` ghi đè phương thức `printInfo()` để xuất thông tin đặc thù (`warrantyMonths`, `artist`, `mileage`).
* **Encapsulation:** Đóng gói trạng thái đấu giá, lịch sử `BidTransaction` (trả về danh sách bất biến `Collections.unmodifiableList` / `List.copyOf`) và bảo vệ thông tin nhạy cảm bằng mật khẩu băm.
* **Factory Pattern (`ItemFactory`):** Tạo tập trung 3 loại sản phẩm (`Electronics`, `Art`, `Vehicle`) theo loại đầu vào.
* **Singleton Pattern (`AuctionManager`, `AppConfig`):** Quản lý tập trung phiên đấu giá và vật phẩm với `ConcurrentHashMap`.
* **Observer Pattern (`AuctionObserver`, `BidListener`, `BidEvent`):** Phát sự kiện thay đổi giá tới các thành phần lắng nghe ngay sau khi giao dịch giá được xác nhận.
* **Bảo mật & Lưu trữ bền vững:**
  * `PasswordHasher`: Băm mật khẩu bằng **PBKDF2WithHmacSHA256** (120.000 vòng lặp + salt 16 byte ngẫu nhiên từ `SecureRandom`), hỗ trợ xác thực thời gian cố định (`MessageDigest.isEqual`).
  * `FileStore`: Khóa thư mục dữ liệu bằng `FileLock`, kiểm soát giải tuần tự hóa bằng `ObjectInputFilter`, ghi file tạm + `fsync` + thay thế nguyên tử (`ATOMIC_MOVE`).

---

## 4. Cấu trúc thư mục (Maven Multi-module)

Dự án giữ nguyên cấu trúc **4 module Maven** với package gốc `com.auction.*`:

```text
online-auction-system-1/
├── pom.xml                       # Parent POM: Java 21, Checkstyle (Google Style), JaCoCo, dependencyManagement
├── common/                       # Domain models (Entity, User, Item, Auction), exceptions & PasswordHasher
├── server/                       # TCP AuctionServer, JSON Lines protocol, UserService, DAOs & FileStore
├── client/                       # Ứng dụng JavaFX (App, Controllers, FXML views, AuctionViewModel)
├── integration-tests/            # Kiểm thử tích hợp xuyên module (Headless Monocle GUI, Socket) & JaCoCo Aggregate
├── scripts/                      # Script tiện ích: build.sh, server.sh, demo-server.sh, client.sh, check_*.py
├── docs/                         # Tài liệu giao thức (docs/protocol.md), quyết định kỹ thuật (docs/decisions.md)
└── .github/workflows/ci.yml      # GitHub Actions CI: verify headless, kiểm tra kiến trúc & độ phủ >= 60%
```

---

## 5. Yêu cầu môi trường & Hướng dẫn chạy

### 5.1. Yêu cầu cài đặt
* **JDK 21** (có đầy đủ `java` và `javac`).
* **Maven 3.8.7+**.
* **Python 3** (dùng cho `scripts/check_architecture.py` và `scripts/check_coverage.py`).
* Môi trường Desktop (GTK3 / X11 hoặc Wayland) khi mở giao diện JavaFX trực tiếp.

### 5.2. Lấy mã nguồn
```bash
git clone https://github.com/lphucxyz-alt/online-auction-system-1.git
cd online-auction-system-1
git checkout dev
```

### 5.3. Cách 1 — Chạy nhanh bằng bộ script tiện ích (Khuyến nghị trên Linux/macOS)

Mở **Terminal 1** để đóng gói Fat JAR và khởi động Server:
```bash
./scripts/server.sh
# Hoặc dùng kho dữ liệu demo tách biệt (data/local-demo):
# ./scripts/demo-server.sh
```

Mở **Terminal 2** (và các terminal tiếp theo nếu muốn mở nhiều cửa sổ) để chạy Client JavaFX:
```bash
./scripts/client.sh
# Hoặc truyền tên tài khoản muốn thử (tuỳ chọn):
# ./scripts/client.sh seller
```

### 5.4. Cách 2 — Chạy trực tiếp bằng lệnh Maven / Fat JAR

```bash
# 1. Đóng gói Server kèm toàn bộ phụ thuộc thành Fat JAR (server/target/server-1.0-SNAPSHOT-all.jar)
mvn -B -ntp -pl server -am package -DskipTests

# 2. Chạy Server từ Fat JAR
java -Dauction.host=127.0.0.1 -Dauction.port=5000 -Dauction.data=data \
  -jar server/target/server-1.0-SNAPSHOT-all.jar

# 3. Ở terminal khác: cài đặt module common vào .m2 local rồi chạy JavaFX Client
mvn -B -ntp -pl common install -DskipTests -Dcheckstyle.skip=true -Djacoco.skip=true
mvn -f client/pom.xml -Dauction.host=127.0.0.1 -Dauction.port=5000 javafx:run
```

### 5.5. Tài khoản thử nghiệm sẵn có trên Client (`LocalAuthStorage`)

Trên giao diện đăng nhập (`login.fxml`) ở nhánh `dev` hiện tại, bạn có thể đăng ký tài khoản `BIDDER` mới (mật khẩu từ 6 ký tự trở lên) hoặc dùng các tài khoản mẫu sau:

| Tên đăng nhập | Mật khẩu | Vai trò |
|---|---|---|
| `seller` | `123456` | `SELLER` |
| `alice` | `123456` | `BIDDER` |
| `admin` | `123456` | `ADMIN` |

### 5.6. Tham số cấu hình hệ thống

| Tham số JVM (`-D...`) | Biến môi trường (trong `scripts/`) | Giá trị mặc định | Ý nghĩa |
|---|---|---|---|
| `-Dauction.host` | `AUCTION_HOST` | `127.0.0.1` | Địa chỉ IP/hostname lắng nghe hoặc kết nối Server |
| `-Dauction.port` | `AUCTION_PORT` | `5000` | Cổng TCP Socket |
| `-Dauction.data` | `AUCTION_DATA` | `data` | Thư mục lưu `auction-state.bin` và `server.lock` |
| `-Dauction.username` | `AUCTION_USER` | *(trống)* | Tên người dùng gợi ý khi khởi chạy Client |

---

## 6. Kiểm thử tự động, Độ phủ & CI/CD

Dự án sử dụng **JUnit 5**, **OpenJFX Monocle** (chạy kiểm thử GUI JavaFX hoàn toàn không cần màn hình vật lý trên CI), **Maven Checkstyle** (`google_checks.xml`) và **JaCoCo Aggregate**:

```bash
# 1. Biên dịch, chạy toàn bộ Unit Tests + Integration Tests (Headless Monocle) + tạo báo cáo JaCoCo
./scripts/build.sh
# (tương đương: mvn -B -ntp clean verify)

# 2. Kiểm tra ranh giới kiến trúc 4 module và nội dung Server Fat JAR
python3 scripts/check_architecture.py

# 3. Kiểm tra ngưỡng độ phủ dòng tổng hợp (yêu cầu >= 60%)
python3 scripts/check_coverage.py
```

* **Kết quả kiểm thử trên nhánh `dev`:** 151 lượt test PASS (`common`: 122, `server`: 17, `client`: 9, `integration-tests`: 3), độ phủ tổng hợp đạt **70.0%** (`724/1034` dòng).
* **Báo cáo HTML JaCoCo tổng hợp:** `integration-tests/target/site/jacoco-aggregate/index.html`
* **Ảnh chụp màn hình GUI từ kiểm thử Headless:** `integration-tests/target/screenshots/`
* **GitHub Actions:** Tự động kích hoạt khi `push` hoặc mở `pull_request` vào `main`/`dev` (xem `.github/workflows/ci.yml`), tải lên artifact gồm Surefire reports, JaCoCo aggregate, Checkstyle XML, ảnh chụp màn hình và `server-1.0-SNAPSHOT-all.jar`.

---

## 7. Quy trình làm việc nhóm & Phân công nhánh

Các thành viên phát triển trên nhánh riêng theo từng vai trò, gộp vào **`dev`** qua Pull Request để CI kiểm tra trước khi chốt lên **`main`**:

| Vai trò | Thành viên phụ trách | Nhánh công việc | Phạm vi phụ trách |
|---|---|---|---|
| **Vai A** | Vương Ngọc Ánh ([@VuongNgocAnh7070](https://github.com/VuongNgocAnh7070)) | `feature/domain-model` | Thiết kế OOP, Domain Auction (`Entity` / `User` / `Item`), `ItemFactory`, `AuctionManager`, Serialization |
| **Vai B** | Nguyễn Văn Mạnh ([@Manhnv07](https://github.com/Manhnv07)) | `feature/auction-model` | Mô hình phiên đấu giá (`Auction`, `BidTransaction`), khóa đồng thời `ReentrantLock`, `AuctionObserver` |
| **Vai C** | Nguyễn Đạt ([@DatNguyen-chan](https://github.com/DatNguyen-chan)) | `spike/socket-echo` | Mạng TCP Socket, giao thức JSON Lines (`docs/protocol.md`), `AuctionServer`, `UserService`, `DAO`, `FileStore` |
| **Vai D** | Tiến Vinh ([@tienvinhvu02-crypto](https://github.com/tienvinhvu02-crypto)) | `feature/client-detail-ui` | Giao diện người dùng JavaFX/FXML, điều hướng màn hình và kết nối mạng phía Client |
| **Vai E** | Lê Quang Phúc ([@lphucxyz-alt](https://github.com/lphucxyz-alt)) | `feature/maven-setup` | Thiết kế Biểu đồ lớp (`BDN7.drawio.png`), kiến trúc Maven đa module, Shade Fat JAR, Monocle Headless, Checkstyle, JaCoCo, CI/CD & Scripts |
