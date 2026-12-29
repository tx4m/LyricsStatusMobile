# Lyrics Status Mobile

Android app thử nghiệm nhận diện nhạc từ thông báo Spotify và YouTube Music, sau đó tra cứu lời bài hát từ LRCLIB.

## Phiên bản 0.2.0

### Đã có trong mã nguồn
- Công tắc bật/tắt trong ứng dụng.
- Trạng thái quyền Notification Access.
- Đọc tiêu đề/nghệ sĩ từ thông báo Spotify và YouTube Music sau khi người dùng tự cấp quyền.
- Xử lý thông báo đang hoạt động khi bật app trong lúc nhạc đã phát.
- Tra cứu LRCLIB; ưu tiên lời đồng bộ nếu nguồn có dữ liệu.
- Cập nhật giao diện tự động khi dữ liệu bài hát/lời thay đổi.
- Hủy yêu cầu cũ và tránh kết quả bài hát cũ ghi đè bài mới.
- Giới hạn thời gian mạng và đóng kết nối sau yêu cầu.

### Chưa có
- Discord Rich Presence.
- Hiển thị lời chạy từng dòng theo vị trí phát nhạc.
- Kiểm thử trên thiết bị Android thực tế/ColorOS.

Discord Rich Presence trên Discord Android không tương đương RPC cục bộ của Discord desktop. Cần xác minh cơ chế tích hợp phù hợp trước khi công bố tính năng này hoạt động.

## Cài đặt và sử dụng
1. Cài APK.
2. Mở ứng dụng và nhấn "MỞ CÀI ĐẶT QUYỀN THÔNG BÁO".
3. Bật quyền cho Lyrics Status Mobile trong Android.
4. Quay lại app, nhấn "BẬT LYRICS STATUS".
5. Phát nhạc trên Spotify hoặc YouTube Music.

Cần Internet để tra cứu lời. Tên bài hát và nghệ sĩ được gửi tới LRCLIB trong truy vấn tìm kiếm. App chỉ xử lý thông báo từ hai ứng dụng được liệt kê trong mã nguồn và chỉ khi công tắc đang bật.

## Build APK
GitHub Actions chạy workflow Android APK sau mỗi lần push lên nhánh main. Vào tab Actions, chọn lần chạy mới nhất và tải artifact LyricsStatusMobile-debug-apk.
