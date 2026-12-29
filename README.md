# Lyrics Status Mobile

Android app thử nghiệm nhận diện bài nhạc từ thông báo Spotify và YouTube Music, sau đó tra cứu lời bài hát từ LRCLIB.

## Phiên bản 0.2.0

### Đã có trong mã nguồn
- Công tắc bật/tắt trong ứng dụng.
- Trạng thái quyền Notification Access.
- Đọc tiêu đề/nghệ sĩ từ thông báo Spotify và YouTube Music sau khi người dùng tự cấp quyền.
- Xử lý thông báo đang hoạt động khi dịch vụ Notification Listener kết nối.
- Tra cứu LRCLIB; ưu tiên lời đồng bộ nếu nguồn có dữ liệu.
- Cập nhật giao diện tự động khi dữ liệu bài hát/lời thay đổi.
- Hủy tác vụ cũ, tránh truy vấn lặp từ các lần cập nhật media liên tiếp và tránh lời của bài cũ ghi đè bài mới.
- Giới hạn thời gian mạng và đóng kết nối sau yêu cầu.

### Chưa có
- Discord Rich Presence trong APK.
- Hiển thị lời chạy từng dòng theo vị trí phát nhạc.
- Kiểm thử trên thiết bị Android thực tế/ColorOS.

## Hướng tích hợp Discord Rich Presence

Discord hiện đã hỗ trợ Rich Presence trực tiếp trên Android qua Discord Social SDK từ phiên bản SDK 1.10+. Phương án chính thức này yêu cầu Discord được cài và đăng nhập trên điện thoại, ứng dụng phải có Discord Application ID hợp lệ và bật Social SDK trong Developer Portal. Với luồng RPC trực tiếp trên Android, tài liệu Discord cho biết không cần OAuth đăng nhập riêng; SDK được gọi từ ứng dụng Android.

Để tích hợp vào dự án này cần bổ sung thư viện Discord Social SDK cho Android, Android NDK/CMake và cầu nối JNI từ Kotlin sang C++. Bộ SDK được tải trong Developer Portal sau khi bật Social SDK cho ứng dụng, nên chưa thể đóng gói thư viện giả hoặc tuyên bố Rich Presence đã hoạt động khi chưa có gói SDK chính thức và Application ID.

Tài liệu chính thức:
- Rich Presence: https://docs.discord.com/developers/discord-social-sdk/development-guides/setting-rich-presence
- Social SDK trên mobile: https://docs.discord.com/developers/discord-social-sdk/core-concepts/mobile

## Cài đặt và sử dụng
1. Cài APK.
2. Mở ứng dụng và nhấn "MỞ CÀI ĐẶT QUYỀN THÔNG BÁO".
3. Bật quyền cho Lyrics Status Mobile trong Android.
4. Quay lại app, nhấn "BẬT LYRICS STATUS".
5. Phát nhạc trên Spotify hoặc YouTube Music.

Cần Internet để tra cứu lời. Tên bài hát và nghệ sĩ được gửi tới LRCLIB trong truy vấn tìm kiếm. App chỉ xử lý thông báo từ hai ứng dụng được liệt kê trong mã nguồn và chỉ khi công tắc đang bật.

## Build APK
GitHub Actions chạy workflow Android APK sau mỗi lần push lên nhánh main. Vào tab Actions, chọn lần chạy mới nhất và tải artifact LyricsStatusMobile-debug-apk.
