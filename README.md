# Lyrics Status Mobile

Android app thử nghiệm nhận diện nhạc từ thông báo Spotify và YouTube Music, rồi tra cứu lời bài hát trên LRCLIB.

## Phiên bản 0.1.0
- Công tắc bật/tắt trong ứng dụng.
- Đọc tên bài hát/nghệ sĩ từ thông báo sau khi người dùng cấp quyền Notification Access.
- Tra cứu lời bài hát, ưu tiên lời đồng bộ nếu LRCLIB có dữ liệu.
- Chưa tích hợp Discord Rich Presence. Discord Android không cung cấp RPC cục bộ giống Discord desktop; cần nghiên cứu và kiểm thử phương án riêng trước khi cam kết.

## Cách dùng
1. Cài APK.
2. Mở ứng dụng, nhấn "Cấp quyền đọc thông báo nhạc".
3. Bật quyền cho Lyrics Status Mobile trong cài đặt Android.
4. Quay lại app, bật công tắc.
5. Phát nhạc và nhấn "Làm mới".

Cần Internet để tra cứu lời. App chỉ xử lý thông báo Spotify và YouTube Music khi công tắc đang bật.

## Build APK
GitHub Actions tự build APK sau mỗi lần push lên nhánh main. Vào tab Actions, mở workflow Android APK và tải artifact LyricsStatusMobile-debug-apk.
