# Online Auction System — Hệ thống Đấu giá Trực tuyến

Bài tập lớn môn **Lập trình nâng cao (`UET.CS2043`)** — Trường Đại học Công nghệ, Đại học Quốc gia Hà Nội (UET – VNU).

- **Lớp học phần:** `2627I UET.CS2043 4`
- **Nhóm thực hiện:** Nhóm 7
- **Giảng viên hướng dẫn:** Nguyễn Vũ Bình Dương ([@nguyenvubinhduong](https://github.com/nguyenvubinhduong))
- **Báo cáo BTL (PDF):** [`Bao_cao_BTL_Nhom7.pdf`](Bao_cao_BTL_Nhom7.pdf)

---

## 1. Mô tả bài toán và phạm vi hệ thống

**Online Auction System** là ứng dụng đấu giá trực tuyến nhiều người dùng theo mô hình Client–Server (tham khảo *eBay Auctions*). Người bán đăng tải sản phẩm kèm giá khởi điểm và khung thời gian phiên; nhiều người mua cùng kết nối qua mạng để theo dõi diễn biến theo thời gian thực và cạnh tranh trả giá cho tới khi phiên tự động kết thúc.

### Phạm vi & Quy tắc nghiệp vụ
- **Phân quyền 3 vai trò (`Role`):**
  - **Bidder (`BIDDER`):** Đăng ký/đăng nhập, xem danh sách và chi tiết phiên đấu giá, đặt giá theo thời gian thực, theo dõi lịch sử trả giá và xác nhận thanh toán mô phỏng khi thắng cuộc.
  - **Seller (`SELLER`):** Đăng ký/đăng nhập, tạo/sửa/xóa sản phẩm đấu giá (khi còn ở trạng thái nháp `OPEN`), chủ động mở sớm hoặc hủy phiên của mình.
  - **Admin (`ADMIN`):** Giám sát toàn bộ tài khoản người dùng (ẩn mật khẩu băm) và quản lý/hủy mọi phiên đấu giá trên hệ thống.
- **Vòng đời phiên đấu giá (`AuctionStatus`):**
  ```text
  OPEN  ──(start / đến giờ mở)──▶  RUNNING  ──(hết giờ / finish)──▶  FINISHED  ──(PAY_AUCTION)──▶  PAID
    │                                 │                                  │
    └────────────(cancel)─────────────┴─────────────(cancel)─────────────┴──▶  CANCELED
  ```
- **Kiểm soát tập trung tại Server:** Mọi quy tắc hợp lệ (trạng thái `RUNNING`, trong khung `[startTime, endTime)`, giá mới `> currentPrice` và `<= 10^15` VNĐ, không tự đặt giá sản phẩm của mình) đều được kiểm định tại Server trong khóa độc lập theo từng phiên (`ReentrantLock`).
- **Giới hạn phạm vi BTL:** Hệ thống chạy TCP Socket không mã hóa phục vụ demo cục bộ (`localhost` / mạng tin cậy), lưu trữ trạng thái bằng `FileStore` nhị phân cục bộ (`auction-state.bin`) và xác nhận thanh toán `PAID` ở mức mô phỏng (không tích hợp cổng thanh toán thật hay CSDL phân tán).

---

## 2. Công nghệ sử dụng, môi trường chạy và yêu cầu cài đặt

### Công nghệ chính
| Thành phần | Công nghệ / Thư viện | Phiên bản |
|---|---|---|
| Ngôn ngữ & Runtime | Java (JDK) | **21** |
| Giao diện người dùng (Client MVC) | JavaFX + FXML | **21.0.7** |
| Giao tiếp mạng & Tuần tự hóa JSON | TCP Socket (UTF-8 JSON Lines v1) + Gson | **2.10.1** |
| Quản lý build & đóng gói | Apache Maven (Multi-module + Shade Fat JAR) | **3.8.7+** |
| Kiểm thử & GUI Headless | JUnit 5 + OpenJFX Monocle | **5.11.4** / **21.0.2** |
| Đo chất lượng & CI/CD | JaCoCo, Checkstyle (`google_checks.xml`), GitHub Actions | **0.8.12** / **3.6.0** |
| Bảo mật & Lưu trữ bền vững | PBKDF2WithHmacSHA256 (120.000 vòng + salt 16B), `FileLock`, `ObjectInputFilter`, `ATOMIC_MOVE` | Chuẩn JDK 21 |

### Yêu cầu cài đặt & kiểm tra môi trường
- **JDK 21** (có đầy đủ `java` và `javac`, thiết lập đúng `JAVA_HOME`).
- **Apache Maven 3.8.7+**.
- **Python 3** (dùng để chạy các script kiểm tra kiến trúc, độ phủ và smoke test).
- Môi trường Desktop (GTK3 / X11 hoặc Wayland trên Linux; Windows 10/11; macOS) khi chạy cửa sổ JavaFX trực tiếp.

Kiểm tra nhanh môi trường trước khi chạy:
```bash
java -version
javac -version
mvn -version
python3 --version
```

---

## 3. Cấu trúc thư mục và các module chính

Dự án được tổ chức theo mô hình **Maven Multi-module gồm 4 module** (package gốc `com.auction.*`), tách biệt rõ giữa tầng miền nghiệp vụ, Server, Client và kiểm thử tích hợp:

```text
online-auction-system-1/
├── pom.xml                       # Parent POM: Java 21, dependencyManagement, JaCoCo, Checkstyle
├── common/                       # Domain models (Entity, User, Item, Auction, BidTransaction),
│                                 # Design Patterns (ItemFactory, AuctionManager, BidListener/AuctionObserver),
│                                 # Exceptions, Money, PasswordHasher, UserView/ItemView
├── server/                       # TCP AuctionServer (Session Pool + Backpressure), ServerMain (Fat JAR),
│                                 # AuctionApplication, UserService, server.protocol (JSON Lines v1),
│                                 # InMemory*Dao & FileStore (FileLock + ObjectInputFilter + ATOMIC_MOVE)
├── client/                       # Ứng dụng JavaFX MVC: App, LoginController, MainController,
│                                 # SellerController, AdminController, AuctionConnection, ClientSession,
│                                 # AuctionViewModel, UiAlerts, client.protocol & 4 màn hình FXML
├── integration-tests/            # Kiểm thử tích hợp GUI Headless (Monocle) với Server thật & JaCoCo Aggregate
├── scripts/                      # build.sh, server.sh, demo-server.sh, client.sh,
│                                 # check_architecture.py, check_coverage.py, check_independent_builds.sh, smoke.py
├── docs/                         # Giao thức Socket (docs/protocol.md), quyết định kỹ thuật (docs/decisions.md)
├── BDN7.drawio(.png)             # Biểu đồ lớp tổng thể hệ thống (draw.io)
├── Bao_cao_BTL_Nhom7.pdf         # Báo cáo Bài tập lớn (tối đa 6 trang)
└── .github/workflows/ci.yml      # GitHub Actions CI: build độc lập 3 module + integration test headless
```

### Kiến trúc tổng thể & Biểu đồ lớp
```mermaid
flowchart LR
    C["Client JavaFX<br/>(FXML + Controller + AuctionConnection)"] <-->|"TCP Socket / JSON Lines v1"| S["AuctionServer<br/>(Session Pool & Backpressure)"]
    S --> A["AuctionApplication & UserService<br/>(PBKDF2, ReentrantLock, Observer, tick)"]
    A --> D["InMemory*Dao & FileStore<br/>(FileLock + ObjectInputFilter + auction-state.bin)"]
```

![Sơ đồ lớp hệ thống](BDN7.drawio.png)

### Sơ đồ lớp chi tiết mở rộng — Vai C & Tầng Server (TCP Socket, Giao thức & Lưu trữ)

![Sơ đồ lớp chi tiết Vai C](docs/diagrams/03-vai-C-server.png)

* **Nối từ sơ đồ tổng (`BDN7.drawio.png` trên nhánh `main`):** Mở rộng cụm Server (`ServerMain`, `AuctionServer`, `AuctionApplication`, `UserService`, `FileStore`), nhận kết nối TCP/JSON từ `AuctionConnection` (Vai D) và thao tác trên `User` / `Auction` (Vai A, B).
* File nguồn draw.io: [`docs/diagrams/03-vai-C-server.drawio`](docs/diagrams/03-vai-C-server.drawio)

File nguồn vẽ bằng draw.io: [`BDN7.drawio`](BDN7.drawio).

Các khối có viền đậm và dấu `...` trên sơ đồ tổng là các điểm mở rộng chi tiết theo từng vai (xem sơ đồ riêng trong `README.md` của từng nhánh hoặc trong các module trên nhánh `dev`):

* **Vai A (Domain Model):** [`docs/diagrams/01-vai-A-domain.png`](docs/diagrams/01-vai-A-domain.png) · [`common/README.md`](common/README.md)
* **Vai B (Auction Core & Concurrency):** [`docs/diagrams/02-vai-B-auction.png`](docs/diagrams/02-vai-B-auction.png) · [`common/README.md`](common/README.md)
* **Vai C (Server Socket & Storage):** [`docs/diagrams/03-vai-C-server.png`](docs/diagrams/03-vai-C-server.png) · [`server/README.md`](server/README.md)
* **Vai D & E (Client JavaFX MVC):** [`docs/diagrams/04-vai-DE-client.png`](docs/diagrams/04-vai-DE-client.png) · [`client/README.md`](client/README.md)

> Chi tiết giao thức trao đổi xem tại [`docs/protocol.md`](docs/protocol.md); các quyết định thiết kế xem tại [`docs/decisions.md`](docs/decisions.md).

---

## 4. Hướng dẫn chạy Server và Client theo thứ tự cụ thể

> **Nguyên tắc chung:** Luôn khởi chạy **Server trước**, chờ Server báo sẵn sàng rồi mới mở các cửa sổ **Client** ở các Terminal riêng. Tất cả lệnh dưới đây đều chạy tại thư mục gốc `online-auction-system-1/`. Không chạy `mvn clean` khi Server/Client đang mở.

### 4.1. Lấy mã nguồn
```bash
git clone https://github.com/lphucxyz-alt/online-auction-system-1.git
cd online-auction-system-1
```

### 4.2. Chạy trên Linux / macOS (Bash / Zsh)

**Bước 1 — Cấp quyền script và build kiểm tra toàn bộ dự án (lần đầu):**
```bash
chmod +x scripts/*.sh scripts/*.py
./scripts/build.sh
# Hoặc biên dịch nhanh bỏ qua test:
# mvn -B -ntp clean install -DskipTests
```

**Bước 2 — Terminal 1: Khởi chạy Server trước (giữ cửa sổ mở liên tục):**
```bash
# Khuyên dùng: chạy với dữ liệu demo tách biệt tại data/local-demo (tự nạp sẵn tài khoản và phiên mẫu khi kho trống)
./scripts/demo-server.sh --demo

# Hoặc chạy với thư mục dữ liệu mặc định (data/):
# ./scripts/server.sh --demo
```
Chờ tới khi Terminal 1 in dòng:
```text
Auction server ready on 127.0.0.1:5000
```
**Giữ nguyên Terminal 1 đang chạy** (không nhấn `Ctrl+C` trong lúc thử nghiệm).

**Bước 3 — Terminal 2, 3, 4: Mở đồng thời nhiều cửa sổ Client JavaFX:**
Mở các tab/cửa sổ Terminal mới tại thư mục `online-auction-system-1/` và chạy từng vai trò:
```bash
# Terminal 2 — Người bán (Seller)
./scripts/client.sh seller

# Terminal 3 — Người mua 1 (Bidder 1)
./scripts/client.sh bidder1

# Terminal 4 — Người mua 2 (Bidder 2) hoặc Quản trị viên (Admin)
./scripts/client.sh bidder2
# ./scripts/client.sh admin
```

**Bước 4 — Đóng ứng dụng gọn gàng:**
Đóng các cửa sổ Client trước, sau đó quay lại Terminal 1 bấm `Ctrl+C` để `ShutdownHook` đóng socket và nhả khóa `server.lock` an toàn.

---

### 4.3. Chạy trên Windows (PowerShell / Command Prompt)

> **Lưu ý trên Windows PowerShell:** Luôn bọc mọi tham số `-D...` trong dấu ngoặc kép `""` (ví dụ `"-Dauction.port=5000"`) để PowerShell không tách dấu chấm `.`.

**Bước 1 — Terminal 1: Biên dịch toàn bộ module và đóng gói Server Fat JAR:**
```powershell
mvn -B -ntp clean install "-DskipTests"
```

**Bước 2 — Terminal 1: Khởi chạy Server với dữ liệu mẫu `--demo` và giữ nguyên cửa sổ:**
```powershell
java "-Dauction.host=127.0.0.1" "-Dauction.port=5000" "-Dauction.data=data\local-demo" -jar server\target\server-1.0-SNAPSHOT-all.jar --demo
```
Chờ thấy dòng `Auction server ready on 127.0.0.1:5000`.

**Bước 3 — Terminal 2, 3, 4: Mở nhiều cửa sổ Client JavaFX song song:**
```powershell
# Terminal 2 — Người bán
mvn -f client\pom.xml "-Dauction.host=127.0.0.1" "-Dauction.port=5000" "-Dauction.username=seller" javafx:run

# Terminal 3 — Người mua 1
mvn -f client\pom.xml "-Dauction.host=127.0.0.1" "-Dauction.port=5000" "-Dauction.username=bidder1" javafx:run

# Terminal 4 — Người mua 2 (hoặc admin)
mvn -f client\pom.xml "-Dauction.host=127.0.0.1" "-Dauction.port=5000" "-Dauction.username=bidder2" javafx:run
```
*(Nếu dùng Git Bash trên Windows, có thể chạy trực tiếp `bash scripts/demo-server.sh --demo` và `bash scripts/client.sh` như Linux.)*

---

### 4.4. Tài khoản demo & Tham số cấu hình

Khi khởi chạy Server kèm cờ `--demo` trên thư mục dữ liệu trống (`AuctionApplication.seedDemo()`), hệ thống tạo sẵn 4 tài khoản mẫu và các phiên đấu giá mẫu:

| Tên đăng nhập | Mật khẩu | Vai trò | Màn hình chính sau đăng nhập |
|---|---|---|---|
| `seller` | `DemoSeller123!` | `SELLER` | Quản lý sản phẩm & phiên (`seller.fxml`) |
| `bidder1` | `DemoBidder123!` | `BIDDER` | Sàn đấu giá realtime (`main.fxml`) |
| `bidder2` | `DemoBidder123!` | `BIDDER` | Sàn đấu giá realtime (`main.fxml`) |
| `admin` | `DemoAdmin123!` | `ADMIN` | Giám sát hệ thống (`admin.fxml`) |

- Ngoài các tài khoản mẫu, người dùng có thể bấm **Đăng ký tài khoản mới** ngay trên màn hình `login.fxml` để tạo tài khoản `BIDDER` hoặc `SELLER` mới (username 2–32 ký tự chữ/số/`_`, mật khẩu 6–128 ký tự).
- Ở chế độ không dùng `--demo`, có thể khởi tạo tài khoản `ADMIN` đầu tiên qua biến môi trường `AUCTION_ADMIN_USER` và `AUCTION_ADMIN_PASSWORD`.

| Tham số JVM (`-D...`) | Biến môi trường (`scripts/`) | Mặc định | Ý nghĩa |
|---|---|---|---|
| `-Dauction.host` | `AUCTION_HOST` | `127.0.0.1` | Địa chỉ IP/hostname lắng nghe hoặc kết nối |
| `-Dauction.port` | `AUCTION_PORT` | `5000` | Cổng TCP Socket (hỗ trợ `0` để cấp cổng ngẫu nhiên khi test) |
| `-Dauction.data` | `AUCTION_DATA` | `data` | Thư mục lưu `auction-state.bin` và `server.lock` |
| `-Dauction.username` | `AUCTION_USER` | *(trống)* | Tên người dùng gợi ý tiêu đề cửa sổ Client |

---

## 5. Danh sách chức năng đã hoàn thành

### 5.1. Nhóm chức năng bắt buộc & Kiến trúc OOP
- [x] **Quản lý người dùng & xác thực:** Đăng ký (`REGISTER`), đăng nhập (`LOGIN`), đăng xuất (`LOGOUT`), phân quyền 3 vai trò `BIDDER`, `SELLER`, `ADMIN`; băm mật khẩu `PBKDF2WithHmacSHA256` (120.000 vòng + salt 16 byte + so sánh constant-time); giới hạn 1 phiên đăng nhập/tài khoản (phiên cũ nhận sự kiện `KICKED_OUT`).
- [x] **Quản lý sản phẩm đấu giá (CRUD):** Phân cấp `Entity` → `Item` (`Electronics`, `Art`, `Vehicle`) khởi tạo qua `ItemFactory`; Seller tạo mới, sửa/xóa khi còn nháp `OPEN` (kiểm tra quyền sở hữu + optimistic lock theo `version`), mở phiên ngay (`START_AUCTION`) hoặc hủy phiên (`CANCEL_AUCTION`); Admin xem danh sách tài khoản (`LIST_USERS` qua `UserView` không lộ `passwordHash`) và quản lý/hủy mọi phiên.
- [x] **Đấu giá trực tiếp & vòng đời phiên:** Đặt giá nguyên dương VNĐ (`PLACE_BID`) lớn hơn giá hiện tại và `<= 10^15`; cập nhật người dẫn đầu (`leader`), lịch sử đặt giá bất biến (`BidTransaction`); đồng hồ server `tick()` tự mở phiên đúng lịch và tự đóng phiên (`FINISHED`), chốt người thắng duy nhất; người thắng xác nhận thanh toán mô phỏng trực tiếp bằng nút trên `main.fxml` (`PAY_AUCTION`: `FINISHED → PAID`; phiên không có bid không thể chuyển `PAID`).
- [x] **Xử lý đấu giá đồng thời (Concurrency) & Realtime Update:** Mỗi `Auction` dùng khóa độc lập `ReentrantLock` kiểm tra trạng thái/thời gian/giá và ghi lịch sử nguyên tử (chống lost update, rollback, hai người cùng thắng); thông báo `BidListener` / `AuctionObserver` **sau khi nhả khóa** để tránh deadlock và cô lập lỗi observer; Server đẩy sự kiện realtime (`NEW_BID`, `AUCTION_UPDATED`, `AUCTION_DELETED`, `AUCTION_FINISHED`) qua TCP Socket tới các Client đã `SUBSCRIBE`, không dùng polling mạng.
- [x] **Xử lý lỗi, ngoại lệ & độ tin cậy:** Phân cấp ngoại lệ miền (`AuctionException`, `InvalidBidException`, `AuctionClosedException`) ánh xạ chuẩn sang `ErrorCode` JSON; bảo vệ slow client bằng hàng đợi gửi giới hạn `256` frame / `8 MiB`; xử lý mất kết nối (`onDisconnect`) & đá phiên trùng (`KICKED_OUT`) trên Client; lưu trữ bền vững bằng `FileStore` (`FileLock` tiến trình, `ObjectInputFilter` danh sách trắng, ghi file tạm + `fsync` + `ATOMIC_MOVE`, fail-closed khi lỗi đĩa).
- [x] **Giao diện người dùng JavaFX (FXML + MVC):** 4 màn hình `login.fxml`, `main.fxml` (2 khung: danh sách phiên & chi tiết + đếm ngược cục bộ + bảng lịch sử trả giá trực tiếp + nút xác nhận thanh toán mô phỏng cho người thắng), `seller.fxml` (CRUD phiên), `admin.fxml` (quản lý phiên & người dùng), xử lý mạng bất đồng bộ và cập nhật UI an toàn qua `Platform.runLater`.
- [x] **Thiết kế OOP & Design Patterns:** Đầy đủ 4 trụ cột OOP (`Abstraction`, `Inheritance`, `Polymorphism` với `printInfo()`, `Encapsulation`) cùng các mẫu **Singleton** (`AuctionManager`, `AppConfig`), **Factory Method** (`ItemFactory`), **Observer** (`BidListener`, `AuctionObserver`) và kiến trúc **MVC + DAO**.

### 5.2. Bảo mật, Độ tin cậy & Hướng mở rộng tùy chọn
- [x] **Các cơ chế bảo mật & vận hành nâng cao đã triển khai:** Băm mật khẩu `PBKDF2WithHmacSHA256` (120.000 vòng + salt 16 byte), giới hạn 1 phiên hoạt động/tài khoản (`KICKED_OUT`), hàng đợi gửi giới hạn chống slow-client (`256` frame / `8 MiB`), `FileStore` nguyên tử (`FileLock` + `ObjectInputFilter` + `fsync` + `ATOMIC_MOVE`), phân trang cursor `afterId` & lịch sử 100 lượt/trang.
- *(Ghi chú phạm vi: Phiên bản hiện tại tập trung hoàn thiện sạch toàn bộ chức năng bắt buộc và các cơ chế ổn định hệ thống; phần biểu đồ đường giá realtime `LineChart` trên `main.fxml` đang được hoàn thiện riêng ở nhánh Vai D.)*

### 5.3. Kiểm thử tự động, Độ phủ & CI/CD
Chạy toàn bộ bộ kiểm chuẩn tích hợp:
```bash
./scripts/build.sh                        # Biên dịch 4 module + JUnit 5 + Monocle Headless + JaCoCo
python3 scripts/check_architecture.py     # Kiểm tra ranh giới 4 module & nội dung Fat JAR
python3 scripts/check_coverage.py         # Kiểm tra ngưỡng độ phủ dòng tổng hợp (>= 60%)
bash scripts/check_independent_builds.sh  # Kiểm tra build & verify độc lập common, server, client
python3 scripts/smoke.py                  # Kiểm thử E2E bằng Fat JAR thật, 5 client & restart bền vững
```

**Kết quả đo kiểm thực tế trên JDK 21 & Maven 3.8.7:**
| Module | Lượt test PASS | Fail / Error / Skip | Độ phủ dòng (JaCoCo Aggregate) |
|---|---:|---|---:|
| `common` | 171 *(gồm `@RepeatedTest(100)` & 100 luồng cạnh tranh)* | 0 / 0 / 0 | 525 / 570 (**92.1%**) |
| `server` | 39 *(Socket IT, FileStore, UserService, Application)* | 0 / 0 / 0 | 661 / 759 (**87.1%**) |
| `client` | 18 *(Headless FXML, Connection/Protocol, Seller & Admin Socket)* | 0 / 0 / 0 | 1073 / 1460 (**73.5%**) |
| `integration-tests` | 4 *(Luồng GUI thật + Server thật qua Monocle)* | 0 / 0 / 0 | Gộp vào 3 module trên |
| **Tổng hợp** | **232** | **0 / 0 / 0** | **2259 / 2789 (81.0% ≥ 60%)** |

- `check_architecture.py`: **5/5 PASS**.
- `smoke.py`: **PASS** (Fat JAR thật, 5 client kết nối đồng thời, đăng ký, admin, đặt giá, realtime push, tự đóng phiên, xác nhận thanh toán mô phỏng và khôi phục trọn vẹn sau khi khởi động lại server).
- **GitHub Actions** (`.github/workflows/ci.yml`): Tự động chạy kiểm tra build độc lập từng module (`standalone` matrix `[common, server, client]`) và kiểm thử tích hợp headless (`integration`), xuất báo cáo Surefire, JaCoCo Aggregate, Checkstyle và ảnh chụp màn hình GUI.

---

## 6. Phân công công việc nhóm (Nhóm 7)

Các thành viên phát triển trên nhánh riêng theo vai trò, tích hợp vào nhánh `dev` qua Pull Request trước khi chốt phiên bản hoàn thiện lên nhánh mặc định `main`:

| Vai trò | Thành viên | Nhánh công việc | Phạm vi phụ trách chính |
|---|---|---|---|
| **Vai A** | Ngọc Anh ([@VuongNgocAnh7070](https://github.com/VuongNgocAnh7070)) | `feature/domain-model` | Thiết kế OOP nền (`Entity`, `User` 3 vai, `Item` 3 loại), `ItemFactory`, `AuctionManager`, `Money`, `UserView`/`ItemView`, Serialization |
| **Vai B** | Văn Mạnh ([@Manhnv07](https://github.com/Manhnv07)) | `feature/auction-model` | Mô hình phiên đấu giá (`Auction`, `BidTransaction`, `AuctionStatus`), khóa đồng thời `ReentrantLock`, `AuctionObserver`/`BidListener`, `AuctionApplication` |
| **Vai C** | Nguyễn Đạt ([@DatNguyen-chan](https://github.com/DatNguyen-chan)) | `spike/socket-echo` | Mạng TCP Socket, giao thức JSON Lines (`docs/protocol.md`), `ServerMain`, `AuctionServer` (Session Pool & Backpressure), `UserService`, `PasswordHasher`, `DAO`, `FileStore` |
| **Vai D** | Tiến Vinh ([@tienvinhvu02-crypto](https://github.com/tienvinhvu02-crypto)) | `feature/client-detail-ui` | Giao diện JavaFX/FXML phía Client (`login.fxml`, `main.fxml`, nút thanh toán mô phỏng & xử lý `KICKED_OUT`), `App`, `LoginController`, `MainController`, `AuctionConnection`, `ClientSession`, `client.protocol` |
| **Vai E** | Quang Phúc ([@lphucxyz-alt](https://github.com/lphucxyz-alt)) | `feature/maven-setup` | Thiết kế Biểu đồ lớp (`BDN7.drawio.png`), kiến trúc Maven 4 module, Seller/Admin Socket UI, Shade Fat JAR, Monocle Headless, Checkstyle, JaCoCo, CI/CD, Scripts & Tài liệu báo cáo |
