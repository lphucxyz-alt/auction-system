\# Giao thức Socket JSON v1



\- \*\*Định dạng:\*\* UTF-8, mỗi thông điệp là một JSON object nằm trên một dòng (tối đa 64 KiB).

\- \*\*Cổng mặc định:\*\* `127.0.0.1:5000`.

\- \*\*Cấu trúc:\*\* `{"type":"LOGIN","requestId":"uuid","payload":{"username":"…"}}`

\- \*\*Phản hồi:\*\* Server trả `RESULT` hoặc `ERROR` kèm theo `requestId`.



\## Cơ chế xử lý mạng nâng cao (Tuần 11-12)

1\. \*\*Chống tràn RAM (Slow Client):\*\* Mỗi Session có một hàng đợi (`BlockingQueue`) giới hạn 256 frame. Nếu Client nhận quá chậm, tổng dung lượng chờ vượt quá 8 MiB, Server sẽ chủ động ngắt kết nối (`disconnect()`) để giải phóng bộ nhớ.

2\. \*\*Xử lý ngắt kết nối đột ngột:\*\* Mọi thao tác đọc/ghi đều nằm trong khối `try-catch`. Nếu Client rút mạng, `IOException` sẽ được ném ra, Server sẽ dọn dẹp Session đó (`sessions.remove`) và hủy luồng Writer.

3\. \*\*Timeout:\*\* Nếu Client kết nối nhưng không gửi bất kỳ dữ liệu nào trong 5 phút, Socket sẽ tự động ném lỗi `SocketTimeoutException` và ngắt kết nối.

4\. \*\*Bảo vệ dữ liệu (File Lock):\*\* FileStore dùng `FileLock` để đảm bảo chỉ 1 tiến trình Server được phép ghi file. Dùng `ATOMIC\_MOVE` để tránh hỏng file khi đang ghi.

