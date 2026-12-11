# Online Auction System — Hệ thống đấu giá trực tuyến

Bài tập lớn Lập trình nâng cao, **Nhóm 7** · Lớp **2627I UET.CS2043 4** · Trường Đại học Công nghệ, ĐHQGHN. Giảng viên hướng dẫn **Nguyễn Vũ Bình Dương**.

[Báo cáo nhóm (PDF, 5 trang)](Bao_cao_BTL_Nhom7.pdf) · [Biểu đồ lớp tổng thể](BDN7.drawio.png) · [Sơ đồ từng vai](docs/diagrams/)

## 1. Nhóm xây dựng gì?

Nhiều người mua có thể cùng theo dõi và trả giá cho một sản phẩm. Máy chủ quyết định lượt nào hợp lệ, lưu kết quả và báo cho các máy khách đang theo dõi. Ứng dụng dùng trong mạng cục bộ, với thanh toán mô phỏng.

| Vai trò | Thao tác trên giao diện |
|---|---|
| Người bán | Tạo phiên, sửa hoặc xóa bản nháp, mở sớm hoặc hủy phiên của mình. |
| Người mua | Chọn phiên, xem chi tiết, trả giá, theo dõi lịch sử và biểu đồ. Người thắng xác nhận thanh toán sau khi phiên kết thúc. |
| Quản trị viên | Xem danh sách tài khoản, giám sát và hủy phiên. |

## 2. Cấu trúc dự án

| Module | Phần nên đọc khi chuẩn bị vấn đáp |
|---|---|
| [common](common/) | Lớp người dùng, sản phẩm, phiên và lượt trả giá. Đọc phương thức `Auction.placeBid` để thấy cách kiểm tra và cập nhật giá. |
| [server](server/) | `AuctionServer` nhận yêu cầu TCP, `AuctionApplication` điều phối nghiệp vụ. DAO truy xuất dữ liệu và `FileStore` lưu trạng thái xuống tệp. |
| [client](client/) | Bốn màn hình JavaFX dùng FXML. Controller lấy dữ liệu từ kết nối mạng và cập nhật giao diện. |
| [integration-tests](integration-tests/) | Chạy các luồng xuyên module, gồm bài kiểm tra hai người mua cùng theo dõi giá qua Socket. |

## 3. Cài đặt và chạy

Cài **JDK 21**, **Maven 3.8.7 trở lên** và dùng môi trường desktop để mở JavaFX. Python 3 dùng cho các script kiểm tra. Chạy lệnh từ thư mục gốc sau khi tải mã.

```sh
git clone https://github.com/lphucxyz-alt/online-auction-system-1.git
cd online-auction-system-1
```

**Linux/macOS.** Chạy hai lệnh sau ở terminal thứ nhất. Chờ dòng `Auction server ready on 127.0.0.1:5000` và giữ terminal mở.

```sh
bash scripts/build.sh
bash scripts/demo-server.sh --demo
```

Mở từng client ở một terminal riêng bằng `bash scripts/client.sh seller`, `bash scripts/client.sh bidder1` và `bash scripts/client.sh bidder2`.

**Windows PowerShell.** Chạy hai lệnh đầu ở terminal thứ nhất. Sau khi server sẵn sàng, chạy lệnh cuối ở mỗi terminal mới để mở một client.

```powershell
mvn -B -ntp clean install
java "-Dauction.data=data/local-demo" -jar server/target/server-1.0-SNAPSHOT-all.jar --demo
mvn -f client/pom.xml javafx:run
```

| Tài khoản demo | Mật khẩu |
|---|---|
| seller | DemoSeller123! |
| bidder1, bidder2 (hai tài khoản riêng) | DemoBidder123! |
| admin | DemoAdmin123! |

Server tạo tài khoản mẫu khi chạy với `--demo` trên kho chưa có người dùng. Dữ liệu demo nằm trong `data/local-demo`.

## 4. Demo biểu đồ giá

1. Đăng nhập bằng `seller`, tạo sản phẩm với giá khởi điểm 100.000 VNĐ và mở phiên.
2. Dùng hai cửa sổ đăng nhập riêng bằng `bidder1` và `bidder2`. Chọn cùng phiên đang ở trạng thái `RUNNING`.
3. Người thứ nhất đặt 110.000 VNĐ, người thứ hai đặt 120.000 VNĐ. Khi nhập giá hãy gõ số nguyên, ví dụ `110000`. Mỗi lượt được chấp nhận tạo một điểm. Hai điểm tạo đoạn thẳng đầu tiên trên biểu đồ.
4. Thử đặt lại 110.000 VNĐ. Máy chủ từ chối, giá dẫn đầu và lịch sử giữ nguyên. Khi hết giờ, người dẫn đầu có thể xác nhận thanh toán.

Nếu màn hình báo **mất kết nối**, kiểm tra terminal server và địa chỉ kết nối, rồi mở lại client và chọn phiên. Nếu phiên đã hết giờ, người bán có thể tạo phiên mới.

## 5. Luồng nghiệp vụ để vấn đáp

- **Vòng đời.** Phiên đi từ `OPEN` đến `RUNNING`, rồi `FINISHED`. Khi người thắng xác nhận thanh toán, phiên chuyển sang `PAID`. Một phiên được hủy mang trạng thái `CANCELED`.
- **Hai người trả cùng một giá.** Trong `Auction.placeBid`, việc kiểm tra thời gian, so sánh với giá hiện tại và ghi lượt trả giá nằm trong cùng một khóa. Sau lượt đầu, lượt sau phải vượt mức giá vừa ghi.
- **Cập nhật trực tiếp.** Khi có lượt hợp lệ, Observer và sự kiện Socket báo cho client đang theo dõi. Controller cập nhật giá, lịch sử và LineChart trên luồng JavaFX.
- **Thiết kế lớp.** Các loại sản phẩm kế thừa `Item` và ghi đè `printInfo()`. `ItemFactory` chọn lớp cần tạo. `AuctionManager` minh họa Singleton. Mô hình phiên kiểm soát thay đổi giá thông qua phương thức nghiệp vụ.
- **Đăng nhập.** Khi đăng ký, server sinh một giá trị ngẫu nhiên gọi là salt và lưu salt cùng kết quả băm mật khẩu bằng PBKDF2-HMAC-SHA-256. Khi đăng nhập, server dùng lại salt đã lưu để tính và so sánh kết quả.
- **Kiểm thử.** Chạy `mvn clean verify` để kiểm tra quy tắc đấu giá, ngoại lệ, đấu giá đồng thời, Socket và giao diện FXML. Chạy `python3 scripts/check_coverage.py` sau đó để xem độ phủ so với ngưỡng 60%. GitHub Actions cũng chạy các kiểm tra khi push.
