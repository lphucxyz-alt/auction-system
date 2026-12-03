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

![Sơ đồ lớp chi tiết Vai B](docs/diagrams/02-vai-B-auction.png)

* **Nối từ sơ đồ tổng (`BDN7.drawio.png` trên nhánh `main`):** Mở rộng chi tiết lớp `Auction` (kế thừa `Entity`, gắn `Item` từ Vai A) và được `AuctionApplication` (Vai C) quản lý.
* **Phạm vi chính:** Máy trạng thái `AuctionStatus`, khóa đồng thời `ReentrantLock` trong `placeBid`, lịch sử `BidTransaction`, thông báo `BidListener` / `AuctionObserver` sau khi mở khóa và ngoại lệ `AuctionException` (`InvalidBidException`, `AuctionClosedException`).
* File nguồn vẽ bằng draw.io: [`docs/diagrams/02-vai-B-auction.drawio`](docs/diagrams/02-vai-B-auction.drawio) · Sơ đồ tổng quan hệ thống: [`BDN7.drawio.png`](BDN7.drawio.png).

File nguồn vẽ bằng draw.io: [`BDN7.drawio`](BDN7.drawio).

Các khối có viền đậm và dấu `...` trên sơ đồ tổng là các điểm mở rộng chi tiết theo từng vai (xem sơ đồ riêng trong `README.md` của từng nhánh hoặc trong các module trên nhánh `dev`):

* **Vai A (`feature/domain-model` — `common`):** Tầng dữ liệu nền gồm `Entity`, `User` (`Bidder`, `Seller`, `Admin`), `Item` (`Electronics`, `Art`, `Vehicle`), `ItemFactory` và `AuctionManager`. Mở rộng thêm `Serializable`, `Role`, `UserView`/`ItemView` (ẩn `passwordHash` khi trả ra ngoài) và `Money` kiểm tra mức giá hợp lệ.
* **Vai B (`feature/auction-model` — `common`):** Lõi xử lý phiên đấu giá (`Auction`, `BidTransaction`, `BidListener`, `AuctionStatus`). Mở rộng thêm đồng bộ đa luồng bằng `ReentrantLock`, thông báo `AuctionObserver` sau khi mở khóa và các ngoại lệ `AuctionException` (`InvalidBidException`, `AuctionClosedException`).
* **Vai C (`spike/socket-echo` — `server`):** Tầng TCP Socket server và lưu trữ (`ServerMain`, `AuctionServer`, `AuctionApplication`, `UserService`, `FileStore`). Mở rộng thêm `AuctionServer.Session`, khung gói tin JSON Lines (`Message`, `JsonLines`, `MessageType`), băm mật khẩu PBKDF2 (`PasswordHasher`), `ApiException` và bản ghi `FileStore.State`.
* **Vai D & E (`feature/client-detail-ui`, `feature/maven-setup` — `client`):** Giao diện JavaFX MVC (`App`, `LoginController`, `MainController`, `SellerController`, `AdminController`, `AuctionConnection`). Mở rộng thêm `AuctionRow / ViewModel`, `UiAlerts` và gói `client.protocol` tách riêng hoàn toàn khỏi `server`.

Xem sơ đồ chi tiết ngay trên nhánh `dev`:
* Vai A & Vai B (`common`): [`common/README.md`](common/README.md)
* Vai C & tầng server (`server`): [`server/README.md`](server/README.md)
* Vai D & Vai E (`client`): [`client/README.md`](client/README.md)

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

## 5. Yêu cầu môi trường & Hướng dẫn chạy bằng Terminal

### 5.1. Yêu cầu cài đặt & Kiểm tra nhanh
* **JDK 21** (có đầy đủ `java` và `javac`).
* **Maven 3.8.7+**.
* **Python 3** (dùng cho `scripts/check_architecture.py` và `scripts/check_coverage.py`).
* Môi trường Desktop (GTK3 / X11 hoặc Wayland trên Linux; Desktop Windows 10/11) khi mở giao diện JavaFX trực tiếp.

Mở Terminal bất kỳ và kiểm tra đúng phiên bản trước khi chạy:
```bash
java -version
javac -version
mvn -version
```

### 5.2. Lấy mã nguồn
```bash
git clone https://github.com/lphucxyz-alt/online-auction-system-1.git
cd online-auction-system-1
# (Tùy chọn nếu muốn lấy code mới nhất đang tích hợp trong tuần:)
# git checkout dev
```

---

### 5.3. Hướng dẫn chạy chi tiết trên Linux / macOS (Bash / Zsh)

> Mở **nhiều cửa sổ/tab Terminal** đều đứng tại thư mục gốc `online-auction-system-1/`. Không chạy `mvn clean` trong lúc Server hoặc Client đang mở.

#### Bước 1 — Cấp quyền thực thi & build kiểm tra lần đầu
```bash
chmod +x scripts/*.sh scripts/*.py
./scripts/build.sh
# Hoặc build nhanh bỏ qua test nếu chỉ muốn biên dịch:
# mvn -B -ntp clean install -DskipTests
```

#### Bước 2 — Terminal 1: Khởi chạy Server (giữ cửa sổ mở liên tục)
* **Cách A — Dùng script tự động (khuyên dùng):**
  ```bash
  ./scripts/server.sh
  # Hoặc chạy với kho dữ liệu demo tách biệt (data/local-demo):
  # ./scripts/demo-server.sh
  ```
* **Cách B — Đóng gói & chạy trực tiếp bằng Fat JAR:**
  ```bash
  mvn -B -ntp -pl server -am package -DskipTests
  java -Dauction.host=127.0.0.1 -Dauction.port=5000 -Dauction.data=data \
    -jar server/target/server-1.0-SNAPSHOT-all.jar
  ```
Chờ tới khi Terminal 1 in dòng `Auction Server đang chạy tại cổng 5000`. **Giữ nguyên Terminal 1 đang chạy** (không bấm `Ctrl+C` trong lúc thử nghiệm).

#### Bước 3 — Terminal 2, 3, 4: Mở nhiều cửa sổ Client JavaFX song song
Mở các tab/cửa sổ Terminal mới tại cùng thư mục `online-auction-system-1/` và chạy từng lệnh riêng:
* **Terminal 2 (Người bán — `seller`):**
  ```bash
  ./scripts/client.sh seller
  ```
* **Terminal 3 (Người mua — `alice`):**
  ```bash
  ./scripts/client.sh alice
  ```
* **Terminal 4 (Quản trị viên — `admin`, hoặc mở thêm Bidder khác):**
  ```bash
  ./scripts/client.sh admin
  ```
*(Nếu không dùng script `client.sh`, bạn có thể chạy trực tiếp bằng Maven: `mvn -B -ntp -pl common install -DskipTests -Dcheckstyle.skip=true -Djacoco.skip=true && mvn -f client/pom.xml -Dauction.host=127.0.0.1 -Dauction.port=5000 javafx:run`).*

#### Bước 4 — Tắt ứng dụng & Xử lý lỗi nhanh trên Linux
* Đóng các cửa sổ Client trước, sau đó quay lại Terminal 1 bấm `Ctrl+C` để dừng Server gọn gàng.
* Nếu báo lỗi cổng `5000` đang bận, kiểm tra tiến trình bằng `ss -lptn 'sport = :5000'` hoặc đổi sang cổng khác:
  ```bash
  AUCTION_PORT=5001 ./scripts/server.sh
  AUCTION_PORT=5001 ./scripts/client.sh
  ```

---

### 5.4. Hướng dẫn chạy chi tiết trên Windows (PowerShell / Command Prompt)

> **Lưu ý cực kỳ quan trọng trên Windows PowerShell:** Luôn **bọc mọi tham số `-D...` trong dấu ngoặc kép `""`** (ví dụ `"-DskipTests"`, `"-Dauction.port=5000"`). Nếu thiếu ngoặc kép, PowerShell tự tách dấu chấm `.` khiến Maven báo lỗi `Unknown lifecycle phase ".port=5000"`. Cú pháp có ngoặc kép bên dưới chạy chuẩn trên **cả PowerShell lẫn CMD**.

#### Bước 1 — Terminal 1 (PowerShell / CMD): Build toàn bộ module & đóng gói Fat JAR
Mở Terminal tại thư mục gốc `online-auction-system-1` (hoặc mở tab Terminal ngay trong IntelliJ IDEA / VS Code):
```powershell
mvn -B -ntp clean install "-DskipTests"
```
*(Muốn chạy kèm kiểm thử và đo JaCoCo luôn thì thay bằng: `mvn -B -ntp clean verify`).*

#### Bước 2 — Terminal 1: Khởi chạy Server và giữ nguyên cửa sổ
```powershell
java "-Dauction.host=127.0.0.1" "-Dauction.port=5000" "-Dauction.data=data" -jar server\target\server-1.0-SNAPSHOT-all.jar
```
Khi thấy dòng `Auction Server đang chạy tại cổng 5000`, để nguyên Terminal 1 chạy nền (không tắt cửa sổ này).

#### Bước 3 — Terminal 2, 3, 4: Mở nhiều cửa sổ Client JavaFX song song
Mở các cửa sổ PowerShell / CMD mới (cùng đứng tại `online-auction-system-1`) cho từng người dùng:
* **Terminal 2 (Người bán — `seller`):**
  ```powershell
  mvn -f client\pom.xml "-Dauction.host=127.0.0.1" "-Dauction.port=5000" "-Dauction.username=seller" javafx:run
  ```
* **Terminal 3 (Người mua — `alice`):**
  ```powershell
  mvn -f client\pom.xml "-Dauction.host=127.0.0.1" "-Dauction.port=5000" "-Dauction.username=alice" javafx:run
  ```
* **Terminal 4 (Quản trị viên — `admin`):**
  ```powershell
  mvn -f client\pom.xml "-Dauction.host=127.0.0.1" "-Dauction.port=5000" "-Dauction.username=admin" javafx:run
  ```
*(Mẹo: Nếu máy Windows đã cài **Git for Windows**, bạn có thể mở **Git Bash** và gõ thẳng `bash scripts/server.sh` và `bash scripts/client.sh` y hệt như hướng dẫn Linux — toàn bộ file `.sh` đã được chuẩn hóa `LF` trong `.gitattributes`).*

#### Bước 4 — Xử lý lỗi thường gặp trên Windows
* **Lỗi `mvn` hoặc `javac` không nhận diện:** Kiểm tra biến môi trường `JAVA_HOME` (trỏ tới JDK 21) và `Path` (có `%JAVA_HOME%\bin` và thư mục `bin` của Maven), hoặc chạy trực tiếp trong Terminal tích hợp của IntelliJ IDEA sau khi chọn Project SDK 21.
* **Lỗi trùng cổng `5000` (`Address already in use`):** Kiểm tra tiến trình đang chiếm cổng bằng:
  ```powershell
  netstat -ano | findstr :5000
  ```
  Tắt tiến trình cũ bằng `taskkill /PID <PID> /F` hoặc đổi tham số `"-Dauction.port=5001"` ở cả lệnh Server và Client.
* **Lỗi `Data directory đang được dùng`:** Do còn một cửa sổ Server cũ đang giữ file khóa `data\server.lock` — tắt cửa sổ Server cũ hoặc trỏ sang thư mục mới bằng `"-Dauction.data=data\demo2"`.

### 5.5. Tài khoản thử nghiệm sẵn có trên Client (`LocalAuthStorage`)

Trên giao diện đăng nhập (`login.fxml`), bạn có thể đăng ký tài khoản `BIDDER` mới (mật khẩu từ 6 ký tự trở lên) hoặc dùng các tài khoản mẫu sau:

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
# Linux / macOS:
./scripts/build.sh
# Windows (PowerShell / CMD):
# mvn -B -ntp clean verify

# 2. Kiểm tra ranh giới kiến trúc 4 module và nội dung Server Fat JAR
python3 scripts/check_architecture.py   # Windows dùng: python scripts\check_architecture.py

# 3. Kiểm tra ngưỡng độ phủ dòng tổng hợp (yêu cầu >= 60%)
python3 scripts/check_coverage.py       # Windows dùng: python scripts\check_coverage.py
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
| **Vai A** | Ngọc Anh ([@VuongNgocAnh7070](https://github.com/VuongNgocAnh7070)) | `feature/domain-model` | Thiết kế OOP, Domain Auction (`Entity` / `User` / `Item`), `ItemFactory`, `AuctionManager`, Serialization |
| **Vai B** | Văn Mạnh ([@Manhnv07](https://github.com/Manhnv07)) | `feature/auction-model` | Mô hình phiên đấu giá (`Auction`, `BidTransaction`), khóa đồng thời `ReentrantLock`, `AuctionObserver` |
| **Vai C** | Nguyễn Đạt ([@DatNguyen-chan](https://github.com/DatNguyen-chan)) | `spike/socket-echo` | Mạng TCP Socket, giao thức JSON Lines (`docs/protocol.md`), `AuctionServer`, `UserService`, `DAO`, `FileStore` |
| **Vai D** | Tiến Vinh ([@tienvinhvu02-crypto](https://github.com/tienvinhvu02-crypto)) | `feature/client-detail-ui` | Giao diện người dùng JavaFX/FXML, điều hướng màn hình và kết nối mạng phía Client |
| **Vai E** | Quang Phúc ([@lphucxyz-alt](https://github.com/lphucxyz-alt)) | `feature/maven-setup` | Thiết kế Biểu đồ lớp (`BDN7.drawio.png`), kiến trúc Maven đa module, Shade Fat JAR, Monocle Headless, Checkstyle, JaCoCo, CI/CD & Scripts |
