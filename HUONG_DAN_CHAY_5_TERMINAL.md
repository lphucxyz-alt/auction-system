# Hướng Dẫn Chạy 5 Terminal (Linux & Windows) và Sử Dụng Chi Tiết Ứng Dụng Đấu Giá Trực Tuyến

Tài liệu này hướng dẫn từng bước từ lúc tải mã nguồn đến khi mở **5 cửa sổ Terminal song song** (**1 Server + 4 Client: Người bán, Người mua 1, Người mua 2, Quản trị viên**) trên **Linux / macOS** và **Windows (PowerShell / CMD / Git Bash)**, cùng kịch bản thao tác chi tiết toàn bộ chức năng của ứng dụng.

---

## 1. Yêu cầu môi trường & Tải mã nguồn

Cần cài sẵn trên máy:
* **JDK 21** (đầy đủ cả `java` và `javac`, khuyến nghị Temurin / Oracle JDK 21)
* **Apache Maven 3.8.7+**
* **Git**
* *(Linux chạy giao diện JavaFX cần môi trường Desktop có GTK3)*

Mở Terminal kiểm tra nhanh:

```bash
java -version
javac -version
mvn -version
```

Tải mã nguồn và di chuyển vào thư mục dự án:

```bash
git clone https://github.com/lphucxyz-alt/auction-system.git
cd auction-system
```

---

## 2. Sơ đồ 5 Terminal cần mở

Ứng dụng chạy theo mô hình **Client–Server qua TCP Socket (JSON Lines)**. **Luôn mở Terminal 1 (Server) trước và giữ mở suốt quá trình dùng**, sau đó mở lần lượt các cửa sổ Client:

| Terminal | Vai trò | Tài khoản dùng thử (`--demo`) | Mật khẩu | Chức năng chính trên giao diện |
| :--- | :--- | :--- | :--- | :--- |
| **Terminal 1** | **Server** | *(chạy nền cổng `5000`)* | — | Nhận kết nối Socket, kiểm quyền, xử lý đặt giá đa luồng, đẩy sự kiện Realtime, lưu snapshot `auction-state.bin`. |
| **Terminal 2** | **Người bán** (`SELLER`) | `seller` | `DemoSeller123!` | Tạo phiên mới, sửa/xóa nháp, bấm **Bắt đầu** mở phiên, theo dõi diễn biến, hủy phiên khi chưa có lượt đặt. |
| **Terminal 3** | **Người mua 1** (`BIDDER`) | `bidder1` | `DemoBidder123!` | Xem danh sách, đặt giá thủ công, bật/tắt **Auto-bid**, xem **Biểu đồ giá** & **Lịch sử**, xác nhận thanh toán khi thắng. |
| **Terminal 4** | **Người mua 2** (`BIDDER`) | `bidder2` | `DemoBidder123!` | Cạnh tranh giá trực tiếp với `bidder1` để kiểm chứng cập nhật Realtime không cần bấm tải lại. |
| **Terminal 5** | **Quản trị** (`ADMIN`) | `admin` | `DemoAdmin123!` | Bấm **Quản lý tài khoản** xem danh sách user (không lộ mật khẩu), giám sát & **Hủy phiên** vi phạm của mọi người bán. |

> **Lưu ý về cờ `--demo`:** Cờ `--demo` chỉ tự tạo 4 tài khoản trên và 3 sản phẩm mẫu khi **thư mục dữ liệu đang trống**. Nó không ghi đè hay đổi mật khẩu của kho dữ liệu đã tồn tại từ lần chạy trước.

---

## 3. Cách chạy 5 Terminal trên Linux / macOS

### Bước 0 — Build kiểm tra 1 lần duy nhất *(tùy chọn, nên chạy lần đầu)*
Tại thư mục gốc `auction-system/`:

```bash
mvn -B -ntp clean verify
```
*(Lưu ý: không chạy lệnh `mvn clean` khi các cửa sổ Client đang mở.)*

### Terminal 1 — Khởi chạy Server (dùng kho demo riêng `data/local-demo`)

```bash
cd auction-system
bash scripts/demo-server.sh
```

*(Hoặc chạy thủ công không qua script:)*
```bash
mvn -B -ntp -f server/pom.xml package -DskipTests
java -Dauction.host=127.0.0.1 -Dauction.port=5000 -Dauction.data=data/local-demo -jar server/target/server-1.0-SNAPSHOT-all.jar --demo
```

✅ Chờ tới khi Terminal 1 in dòng:
```text
Auction server ready on 127.0.0.1:5000
```
**Giữ nguyên Terminal 1 đang chạy** (không đóng cửa sổ này).

### Terminal 2, 3, 4, 5 — Mở 4 cửa sổ Client JavaFX song song

Mở **4 cửa sổ / tab Terminal riêng**, mỗi cửa sổ đứng tại thư mục gốc `auction-system/` và chạy tương ứng:

* **Terminal 2 (Người bán — `seller`):**
  ```bash
  bash scripts/client.sh seller
  ```
* **Terminal 3 (Người mua 1 — `bidder1`):**
  ```bash
  bash scripts/client.sh bidder1
  ```
* **Terminal 4 (Người mua 2 — `bidder2`):**
  ```bash
  bash scripts/client.sh bidder2
  ```
* **Terminal 5 (Quản trị viên — `admin`):**
  ```bash
  bash scripts/client.sh admin
  ```

*(Chạy trực tiếp bằng Maven nếu không dùng script: `mvn -f client/pom.xml -Dauction.host=127.0.0.1 -Dauction.port=5000 -Dauction.username=seller javafx:run`.)*

*(Tùy chọn **Terminal 6** — thử đăng ký người mua mới hoặc thử tính năng đá phiên trùng `KICKED_OUT`: chạy `bash scripts/client.sh bidder3`.)*

---

## 4. Cách chạy 5 Terminal trên Windows (PowerShell / CMD / Git Bash)

> ⚠️ **Lưu ý cực kỳ quan trọng khi dùng Windows PowerShell:**
> Luôn **bọc mọi tham số `-D...` trong dấu ngoặc kép `""`** (ví dụ `"-Dauction.port=5000"`). Nếu bỏ ngoặc kép, PowerShell tự tách dấu chấm `.` khiến Maven báo lỗi `Unknown lifecycle phase ".port=5000"`. Toàn bộ lệnh dưới đây chạy chuẩn trên **cả PowerShell lẫn Command Prompt (CMD)**.

### Cách A — Dùng PowerShell hoặc CMD (chạy trực tiếp bằng Maven & Java)

#### Terminal 1 — Đóng gói Server Fat JAR & Khởi chạy Server
Mở cửa sổ PowerShell / CMD tại thư mục gốc `auction-system`:

```powershell
mvn -B -ntp -f server\pom.xml package "-DskipTests"
java "-Dauction.host=127.0.0.1" "-Dauction.port=5000" "-Dauction.data=data\local-demo" -jar server\target\server-1.0-SNAPSHOT-all.jar --demo
```

✅ Chờ tới khi thấy dòng `Auction server ready on 127.0.0.1:5000`, **giữ nguyên Terminal 1 đang chạy**.

#### Terminal 2, 3, 4, 5 — Mở 4 cửa sổ Client JavaFX song song
Mở **4 cửa sổ PowerShell / CMD mới** (cùng đứng tại thư mục gốc `auction-system`) và chạy lần lượt:

* **Terminal 2 (Người bán — `seller`):**
  ```powershell
  mvn -f client\pom.xml "-Dauction.host=127.0.0.1" "-Dauction.port=5000" "-Dauction.username=seller" javafx:run
  ```
* **Terminal 3 (Người mua 1 — `bidder1`):**
  ```powershell
  mvn -f client\pom.xml "-Dauction.host=127.0.0.1" "-Dauction.port=5000" "-Dauction.username=bidder1" javafx:run
  ```
* **Terminal 4 (Người mua 2 — `bidder2`):**
  ```powershell
  mvn -f client\pom.xml "-Dauction.host=127.0.0.1" "-Dauction.port=5000" "-Dauction.username=bidder2" javafx:run
  ```
* **Terminal 5 (Quản trị viên — `admin`):**
  ```powershell
  mvn -f client\pom.xml "-Dauction.host=127.0.0.1" "-Dauction.port=5000" "-Dauction.username=admin" javafx:run
  ```

### Cách B — Dùng Git Bash trên Windows *(nhanh gọn nhất nếu đã cài Git for Windows)*
Mở 5 cửa sổ **Git Bash** tại thư mục `auction-system` và chạy **y hệt lệnh Linux ở Mục 3** (`bash scripts/demo-server.sh` ở Terminal 1, sau đó `bash scripts/client.sh seller`, `bidder1`, `bidder2`, `admin` ở 4 Terminal còn lại).

---

## 5. Hướng dẫn sử dụng ứng dụng chi tiết từng bước

### Bước 1 — Đăng nhập trên 4 cửa sổ Client
Trên màn hình **Đăng nhập** của mỗi cửa sổ:
1. Kiểm tra ô **Địa chỉ server** = `127.0.0.1`, **Cổng** = `5000`.
2. Tham số `seller` / `bidder1` / `bidder2` / `admin` lúc mở lệnh chỉ điền sẵn tên tài khoản. Ở khung **Tài khoản dùng thử trên máy này**, bấm đúng nút tương ứng để tự điền mật khẩu demo:
   * Terminal 2 → bấm **Người bán** → bấm **Đăng nhập →**
   * Terminal 3 → bấm **Người mua 1** → bấm **Đăng nhập →**
   * Terminal 4 → bấm **Người mua 2** → bấm **Đăng nhập →**
   * Terminal 5 → bấm **Quản trị** → bấm **Đăng nhập →**
3. **Nếu muốn tự đăng ký tài khoản mới:** Mở mục **Chưa có tài khoản? Đăng ký**, nhập tên đăng nhập (`2–32` ký tự chữ/số/`_`), mật khẩu (`6–128` ký tự), chọn vai trò **Người mua** hoặc **Người bán** → bấm **Tạo tài khoản**, sau đó nhập lại mật khẩu rồi bấm **Đăng nhập →**. *(Chế độ đăng ký trên GUI không cấp quyền Quản trị để đảm bảo bảo mật.)*

### Bước 2 — Sản phẩm mẫu có sẵn & Người bán tạo/mở phiên (Terminal 2 — `seller`)
Khi chạy `--demo` lần đầu trên kho trống, hệ thống tạo sẵn 3 phiên ở trạng thái Nháp/Chờ mở:
* `Máy ảnh Fujifilm X100` (Điện tử — khởi điểm `8,000,000` VND)
* `Tranh sơn dầu • Nắng Hà Nội` (Tranh — khởi điểm `2,000,000` VND)
* `Vespa Primavera 2023` (Xe — khởi điểm `35,000,000` VND)

Thao tác trên cửa sổ **Người bán (`seller`)**:
1. **Tạo phiên mới:** Bấm nút **+ Tạo phiên** ở góc trên phải:
   * **Tên sản phẩm:** ví dụ `Camera demo`
   * **Mô tả sản phẩm:** mô tả tình trạng, phụ kiện
   * **Nhóm sản phẩm:** chọn `Điện tử` *(Hãng / tháng bảo hành)*, `Tranh` *(Tác giả / năm)*, hoặc `Xe` *(Hãng / số km)*
   * **Giá khởi điểm (VND):** nhập số nguyên dương không dấu phẩy, ví dụ `1000` (tối đa `10^15` VND)
   * **Mở sau (giây):** ví dụ `300` (server sẽ tự mở sau 300s, hoặc bạn có thể mở tay sớm hơn)
   * **Thời lượng (giây):** ví dụ `90` (hoặc `60` nếu muốn xem phiên kết thúc nhanh)
   * **Gia hạn chống bắn tỉa (Anti-sniping):** tick chọn **Gia hạn khi có giá mới trong 10 giây cuối (còn 30 giây)** nếu muốn thử tính năng gia hạn, hoặc bỏ tick nếu muốn phiên đóng đúng giờ.
   * Bấm **Lưu**.
2. **Sửa / Xóa nháp:** Khi phiên còn ở trạng thái **Nháp (`OPEN`)**, chọn phiên ở cột trái → dùng nút **Sửa nháp** hoặc **Xóa nháp** ở cột phải. *(Khi phiên đã bắt đầu chạy, hệ thống khóa 2 nút này để bảo toàn tính công bằng.)*
3. **Mở đấu giá ngay:** Chọn phiên vừa tạo → bấm **Bắt đầu**. Trạng thái lập tức chuyển sang **Đang đấu** trên toàn bộ 4 cửa sổ Client.

### Bước 3 — Hai người mua đấu giá Realtime (Terminal 3 & 4 — `bidder1`, `bidder2`)
1. Ở cột bên trái (**KHÁM PHÁ PHIÊN ĐẤU GIÁ**), cả `bidder1` và `bidder2` có thể dùng ô tìm kiếm, bộ lọc trạng thái hoặc tick **Phiên của tôi**, rồi **bấm chọn cùng một phiên đang ở trạng thái Đang đấu**.
2. **Đặt giá thủ công Realtime:**
   * Trên cửa sổ `bidder1`: nhập `1100` vào ô **Giá đặt (VND)** → bấm **Đặt giá**.
   * Quan sát ngay cửa sổ `bidder2` (và `seller`, `admin`): **GIÁ HIỆN TẠI**, **người dẫn đầu**, tab **BIỂU ĐỒ GIÁ** (đường cong `LineChart`) và tab **LỊCH SỬ ĐẤU GIÁ** tự động cập nhật ngay lập tức mà **không cần bấm Tải lại**.
   * Trên cửa sổ `bidder2`: nhập `1200` → bấm **Đặt giá**.
   * Thử nhập sai (nhập `1100` hoặc giá ≤ giá hiện tại, hoặc chữ): Server từ chối ngay và hiện thông báo đỏ ở thanh trạng thái dưới cùng, giá không bao giờ bị nhảy lùi.
3. **Thử Đấu giá tự động (Auto-bid):**
   * Trên cửa sổ `bidder1`: ở mục **Đấu giá tự động (tùy chọn)**, nhập **Trần auto-bid** = `2000`, **Bước giá** = `100` → bấm **Bật tự động**.
   * Trên cửa sổ `bidder2`: đặt thủ công `1500` → Server lập tức tự động trả giá thay cho `bidder1` cao hơn (nhưng không bao giờ vượt trần `2000`).
   * Nếu `bidder2` đặt `2100` (vượt trần `2000`), `bidder2` giành lại vị trí dẫn đầu.
   * Khi 2 người cùng bật Auto-bid bằng trần nhau, **người đăng ký Auto-bid trước được ưu tiên thắng**. Muốn tắt, bấm nút **Tắt**.
4. **Thử Gia hạn chống bắn tỉa (Anti-sniping):**
   * Với phiên có bật checkbox gia hạn, đặt một lượt giá hợp lệ khi đồng hồ còn **≤ 10 giây cuối** → thời gian còn lại lập tức được gia hạn lên **30 giây** trên mọi cửa sổ.
5. **Xem toàn bộ lịch sử:** Mặc định bảng hiển thị 100 lượt gần nhất; nếu phiên có nhiều lượt đặt, bấm **Tải toàn bộ lịch sử**.

### Bước 4 — Kết thúc phiên & Thanh toán mô phỏng
1. Khi hết thời gian đếm ngược, Server tự động đóng phiên chuyển sang trạng thái **Kết thúc** và công bố người thắng trên tất cả các Client. Mọi lượt đặt giá gửi sau thời điểm đóng đều bị từ chối.
2. **Thanh toán mô phỏng:** Chỉ duy nhất cửa sổ của **người thắng cuộc** mới thấy/bấm được nút **Xác nhận thanh toán (mô phỏng)** → bấm vào để chuyển trạng thái phiên sang **Đã thanh toán (`PAID`)**. *(Các tài khoản khác không có quyền bấm; phiên không có ai đặt giá sẽ không có người thắng và không thể chuyển `PAID`.)*

### Bước 5 — Quản trị hệ thống (Terminal 5 — `admin`)
1. Bấm nút **Quản lý tài khoản** ở góc trên phải để xem danh sách toàn bộ tài khoản đã đăng ký cùng vai trò *(mật khẩu được băm PBKDF2 kèm salt ở Server và không bao giờ gửi xuống Client)*.
2. Admin có thể xem và bấm **Hủy phiên** với bất kỳ phiên vi phạm nào của mọi người bán *(lịch sử đấu giá trước đó vẫn được lưu giữ để đối chiếu)*.

### Bước 6 — Kiểm chứng tính bền vững dữ liệu & Chống đăng nhập trùng (`KICKED_OUT`)
* **Kiểm chứng chống đăng nhập trùng (`KICKED_OUT`):** Mở thêm 1 cửa sổ Client mới, đăng nhập lại đúng tài khoản `bidder1` → cửa sổ `bidder1` cũ lập tức nhận thông báo bị đăng xuất do đăng nhập từ thiết bị khác và quay về màn hình đăng nhập.
* **Kiểm chứng lưu dữ liệu sau khi tắt Server:**
  1. Quay lại **Terminal 1 (Server)** bấm `Ctrl+C` để tắt Server → các cửa sổ Client sẽ báo mất kết nối rõ ràng và không bị treo giao diện.
  2. Chạy lại lệnh khởi động Server ở Terminal 1 trên **cùng thư mục dữ liệu** `data/local-demo`.
  3. Đăng nhập lại trên các Client → toàn bộ tài khoản, phiên đấu giá, lịch sử đặt giá, người thắng và trạng thái `PAID` vẫn còn nguyên vẹn nhờ file snapshot `data/local-demo/auction-state.bin`.

---

## 6. Chạy với kho dữ liệu mới hoặc cổng khác

Mỗi khi muốn bắt đầu một buổi demo hoàn toàn sạch (tạo lại 4 tài khoản mẫu và 3 sản phẩm mẫu mới) mà **không xóa dữ liệu cũ**, chỉ cần đổi `auction.data`:

* **Linux / macOS:**
  ```bash
  AUCTION_DATA=data/demo-lan-2 bash scripts/demo-server.sh
  ```
* **Windows (PowerShell / CMD):**
  ```powershell
  java "-Dauction.host=127.0.0.1" "-Dauction.port=5000" "-Dauction.data=data\demo-lan-2" -jar server\target\server-1.0-SNAPSHOT-all.jar --demo
  ```

Nếu cổng `5000` đang bị ứng dụng khác chiếm, đổi sang cổng khác (ví dụ `5001`) ở **cả lệnh Server lẫn từng lệnh Client**:

* **Linux / macOS:**
  ```bash
  AUCTION_PORT=5001 bash scripts/demo-server.sh
  AUCTION_PORT=5001 bash scripts/client.sh seller
  ```
* **Windows (PowerShell / CMD):**
  ```powershell
  java "-Dauction.host=127.0.0.1" "-Dauction.port=5001" "-Dauction.data=data\local-demo" -jar server\target\server-1.0-SNAPSHOT-all.jar --demo
  mvn -f client\pom.xml "-Dauction.host=127.0.0.1" "-Dauction.port=5001" "-Dauction.username=seller" javafx:run
  ```

---

## 7. Xử lý lỗi thường gặp (Linux & Windows)

| Lỗi gặp phải | Nguyên nhân | Cách khắc phục |
| :--- | :--- | :--- |
| `Không kết nối được server` | Chưa chạy Terminal 1 hoặc sai địa chỉ/cổng. | Kiểm tra Terminal 1 đã in `Auction server ready on 127.0.0.1:5000` chưa; kiểm tra ô Địa chỉ = `127.0.0.1`, Cổng = `5000`. |
| `Unknown lifecycle phase ".port=5000"` *(Windows PowerShell)* | Quên dấu ngoặc kép quanh `-D...`. | Bọc mọi cờ `-D...` trong ngoặc kép: `"-Dauction.port=5000"`, `"-DskipTests"`. |
| `Address already in use` | Đang có một Server cũ chiếm cổng `5000`. | **Linux:** kiểm tra bằng `ss -lptn 'sport = :5000'` rồi bấm `Ctrl+C` ở terminal Server cũ.<br>**Windows:** `netstat -ano \| findstr :5000` rồi `taskkill /PID <PID> /F` (hoặc đổi sang cổng `5001`). |
| `Data directory đang được dùng` | Hai Server đang trỏ cùng một thư mục `data/...` (bị `server.lock` chặn để tránh hỏng file). | Tắt tiến trình Server cũ trước, hoặc đổi sang thư mục khác bằng `-Dauction.data=data/demo-moi`. |
| Sai tài khoản/mật khẩu khi bấm nút dùng thử | Kho dữ liệu đã có tài khoản từ trước nên `--demo` không seed lại mật khẩu mẫu. | Khởi động Server với thư mục kho mới (vd `data/demo-lan-2`) kèm `--demo`. |
| `release version 21 not supported` / không thấy `mvn` | Chưa trỏ `JAVA_HOME` tới JDK 21 hoặc thiếu Maven trong `PATH`. | Kiểm tra `java -version`, `javac -version`, `mvn -version` đều dùng JDK 21 (hoặc chạy trong Terminal của IntelliJ IDEA với Project SDK 21). |
| Đặt giá nhưng không thấy gì thay đổi | Phiên đang ở trạng thái Nháp/Kết thúc hoặc nhập có dấu chấm/phẩy. | Đảm bảo Seller đã bấm **Bắt đầu** (trạng thái **Đang đấu**), nhập **số nguyên thuần** (vd `8100000`, không nhập `8.100.000`). |

---

## 8. Đóng ứng dụng đúng cách

1. Đóng từng cửa sổ Client (bấm nút `X` hoặc **Đăng xuất**).
2. Quay lại **Terminal 1 (Server)** bấm `Ctrl+C` để Server chạy shutdown hook, đóng socket và giải phóng file khóa `server.lock` sạch sẽ.
