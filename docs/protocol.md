# Giao thức Socket JSON Lines (v1)

## 1. Quy ước truyền dẫn & Bảo mật
- **Giao thức tầng vận chuyển:** TCP Socket, mặc định `127.0.0.1:5000` (cấu hình qua `-Dauction.host`, `-Dauction.port`, `-Dauction.data`).
- **Định dạng khung tin (Frame):** UTF-8 JSON Lines — mỗi thông điệp là một JSON object nằm trên **đúng 1 dòng kết thúc bằng `\n`** (yêu cầu tối đa `65.536` byte qua `JsonLines.MAX_FRAME_BYTES`; phản hồi tối đa `4 MiB`).
- **Cấu trúc Envelope (`Message`):**
  ```json
  {"type":"SUBSCRIBE","requestId":"req-001","payload":{"auctionId":"auc-100"}}
  ```
- **Phản hồi từ Server (`AuctionServer`):**
  - Thành công: `{"type":"RESULT","requestId":"req-001","payload":{...}}`
  - Thất bại: `{"type":"ERROR","requestId":"req-001","payload":{"code":"BAD_REQUEST","message":"..."}}`
  - Sự kiện đẩy Realtime (`requestId: null`): `AUCTION_UPDATED`, `AUCTION_DELETED` cho danh sách đang đăng nhập; `NEW_BID`, `AUCTION_FINISHED` cho các phiên đã `SUBSCRIBE`; `KICKED_OUT` khi tài khoản đăng nhập từ phiên khác.
- **Nguyên tắc danh tính & ẩn dữ liệu nhạy cảm:** Mọi yêu cầu sau `LOGIN` sử dụng danh tính gắn trên `Session` phía server (không tin `userId`/`role` do client gửi). Không bao giờ trả `passwordHash`, cấu hình `maxBid` auto-bid của người khác hoặc Java serialized object qua mạng.
- **Thời gian:** Chuẩn ISO-8601 UTC do server quyết định; client hiển thị theo múi giờ cục bộ.
- **Phạm vi bảo mật:** Socket demo chạy không mã hóa trên `localhost` / mạng tin cậy; triển khai Internet cần bọc TLS.

## 2. Danh sách lệnh (`MessageType`)

| Yêu cầu | Payload gửi lên | Quyền / Kết quả |
|---|---|---|
| `REGISTER` | `username`, `password`, `role` (`BIDDER` / `SELLER`) | Công khai; trả `user` công khai (`UserView`, không đăng nhập tự động) |
| `LOGIN` | `username`, `password` | Trả `user`, gắn session; tối đa 1 phiên/tài khoản (phiên cũ nhận `KICKED_OUT`) |
| `LOGOUT` | `{}` | Xóa danh tính phiên và toàn bộ `subscriptions` |
| `LIST_AUCTIONS` | `afterId` (cursor khuyến nghị) hoặc `offset` (mặc định `0`) | Đăng nhập; tối đa 50 phiên theo `id` tăng dần, `nextAfterId`, `nextOffset`, `total` |
| `GET_AUCTION` | `auctionId` | Đăng nhập; trả snapshot `auction` có `version` tăng dần, tối đa 100 bid gần nhất & `historyCount` |
| `GET_HISTORY` | `auctionId`, `offset` (mặc định `0`) | Đăng nhập; trả 100 lượt đặt giá/trang, `nextOffset`, `total` |
| `SUBSCRIBE` | `auctionId` | Đăng nhập; trả snapshot hiện tại và đăng ký nhận `NEW_BID` / `AUCTION_FINISHED` (tối đa 100/session) |
| `UNSUBSCRIBE` | `auctionId` | Hủy theo dõi phiên đấu giá |
| `CREATE_AUCTION` | `name`, `description`, `category` (`ELECTRONICS`/`ART`/`VEHICLE`), `startingPrice`, `extra1`, `extra2`, `startDelaySeconds`, `durationSeconds`, `antiSniping` | `SELLER` / `ADMIN`; trả snapshot `auction` |
| `UPDATE_AUCTION` | `auctionId`, tùy chọn `version` (optimistic lock) và các trường `CREATE_AUCTION` | Chủ sở hữu / `ADMIN`, chỉ khi `OPEN` |
| `DELETE_AUCTION` | `auctionId` | Chủ sở hữu / `ADMIN`, chỉ `OPEN`/`CANCELED` chưa có bid; phát `AUCTION_DELETED` |
| `START_AUCTION` | `auctionId` | Chủ sở hữu / `ADMIN`; bắt đầu ngay, giữ nguyên thời lượng phiên |
| `CANCEL_AUCTION` | `auctionId` | Chủ sở hữu / `ADMIN`; hủy phiên `OPEN`/`RUNNING`/`FINISHED` |
| `PLACE_BID` | `auctionId`, `amount` (số nguyên dương VND `> currentPrice`) | `BIDDER`; đặt giá nguyên tử và phát `NEW_BID` / `AUCTION_UPDATED` |
| `AUTO_BID` | `auctionId`, `maxBid`, `increment` | `BIDDER`; tối đa `10^15` VND, ưu tiên đăng ký sớm khi hòa trần |
| `REMOVE_AUTO_BID` | `auctionId` | `BIDDER`; hủy cấu hình auto-bid của chính mình |
| `PAY_AUCTION` | `auctionId` | Người thắng khi phiên `FINISHED`; thanh toán mô phỏng → `PAID` |
| `LIST_USERS` | `{}` | `ADMIN`; trả danh sách `{id, username, role}` không lộ mật khẩu |

## 3. Mã lỗi chuẩn (`ErrorCode`)

| Mã lỗi | Ý nghĩa |
|---|---|
| `BAD_REQUEST` | JSON hỏng, thiếu/vượt giới hạn `requestId` (tối đa 100 ký tự) hoặc kiểu dữ liệu sai |
| `AUTH_FAILED` | Sai tên đăng nhập hoặc mật khẩu |
| `NOT_LOGGED_IN` | Phiên kết nối chưa đăng nhập hoặc đã bị ngắt bởi `KICKED_OUT` |
| `FORBIDDEN` | Vai trò không đủ quyền hoặc thao tác lên phiên của người khác |
| `NOT_FOUND` | Không tìm thấy phiên đấu giá theo `auctionId` |
| `INVALID_BID` | Mức giá thấp hơn/bằng giá hiện tại hoặc vượt giới hạn hợp lệ |
| `AUCTION_CLOSED` | Phiên đấu giá chưa chạy (`OPEN`) hoặc đã kết thúc (`FINISHED`/`PAID`/`CANCELED`) |
| `CONFLICT` | Trùng tài khoản, phiên đã đổi `version`, sai trạng thái chuyển tiếp hoặc vượt giới hạn session |
| `STORAGE_ERROR` | Lỗi ghi snapshot `FileStore`; server fail-closed cho tới khi khởi động lại |
| `INTERNAL` | Lỗi xử lý nội bộ ngoài dự kiến trên Server |

## 4. Cơ chế xử lý mạng & Lưu trữ bền vững (Tuần 11–12)
1. **Chống tràn RAM (Slow Client Backpressure):** Mỗi `Session` sở hữu hàng đợi gửi giới hạn `256` frame (`ArrayBlockingQueue`) và ngân sách bộ nhớ chờ tối đa `8 MiB` (`MAX_PENDING_OUTPUT_BYTES`, tính cả frame đang ghi ra socket). Nếu client đọc quá chậm hoặc phản hồi vượt `4 MiB`, server chủ động gọi `disconnect()` trên riêng client đó mà không giữ khóa mô hình hay ảnh hưởng các client khác.
2. **Xử lý ngắt kết nối đột ngột & Timeout:** Khung tin vượt `64 KiB` hoặc đứt kết nối giữa chừng ném `IOException`, tự động dọn `subscriptions`, gỡ khỏi `sessions` và hủy luồng writer. Socket đặt `SO_TIMEOUT = 5 phút` để thu hồi kết nối treo.
3. **Bảo vệ dữ liệu (`FileStore`):** Sử dụng khóa tiến trình `FileLock` (`server.lock`) ngăn 2 server cùng mở chung thư mục dữ liệu; lọc danh sách trắng `ObjectInputFilter` khi nạp snapshot; ghi ra file tạm + `fsync` + `StandardCopyOption.ATOMIC_MOVE` để bảo toàn `auction-state.bin` khi mất điện hoặc gặp lỗi đĩa.
4. **Phân trang an toàn (`afterId`):** `LIST_AUCTIONS` hỗ trợ con trỏ `afterId`/`nextAfterId` để tránh trượt phần tử khi phiên ở trang trước bị xóa trong lúc duyệt; `GET_HISTORY` phân trang lịch sử đầy đủ theo từng khối 100 lượt.
5. **Ranh giới đóng gói:** Client dùng `com.auction.client.protocol.*`, Server dùng `com.auction.server.protocol.*` và chỉ Server sở hữu `FileStore` / `UserService`. Chạy kiểm tra độc lập bằng `bash scripts/check_independent_builds.sh` và kiểm thử Fat JAR thật bằng `python3 scripts/smoke.py`.
