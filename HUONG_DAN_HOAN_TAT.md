# Hướng dẫn hoàn tất & Xuất file APK (AutoCar OS)

Dự án đã được khởi tạo đầy đủ 5 thành phần và có thể chạy ngay ở **Chế độ Demo/Mock** mà không bị crash. Để đưa vào vận hành thực tế (Production), hãy thực hiện các bước sau:

---

## 1. Điền API Key & Khóa bảo mật thật

### A. Ứng dụng Android (`/android-app`)
Mở file [AppConfig.kt](file:///d:/Androidcar/android-app/app/src/main/java/com/autocar/os/core/config/AppConfig.kt) và thay thế các giá trị `PLACEHOLDER_...`:
- **Dòng 9 (`SUPABASE_URL`)**: URL dự án Supabase (ví dụ `https://xxxx.supabase.co`).
- **Dòng 10 (`SUPABASE_ANON_KEY`)**: Supabase Anon Public Key.
- **Dòng 13 (`RS256_PUBLIC_KEY`)**: Public Key RS256 (chuỗi Base64 PEM, bỏ dòng `-----BEGIN/END PUBLIC KEY-----`) khớp với Private Key trên Supabase.
- **Dòng 16 (`MAP_STYLE_URL`)**: URL style bản đồ tối (MapLibre/MapTiler/Mapbox).
- **Dòng 19–20 (`REMOTE_VERSION_URL`, `REMOTE_ADBLOCK_RULES_URL`)**: URL raw tới 2 file trong `/remote-configs` trên GitHub/Cloudflare.

Mở file [native-lib.cpp](file:///d:/Androidcar/android-app/app/src/main/cpp/native-lib.cpp):
- **Dòng 22 (`EXPECTED_APK_SHA256`)**: Dán mã SHA-256 chữ ký Release Keystore của bạn (chữ in hoa, không có dấu `:`) để bật Anti-Tampering khi phát hành.

### B. Backend Supabase (`/backend-supabase`)
1. Chạy file SQL [001_init_schema.sql](file:///d:/Androidcar/backend-supabase/supabase/migrations/001_init_schema.sql) trong **Supabase SQL Editor** để tạo 4 bảng + RLS.
2. Cấu hình biến môi trường theo mẫu [.env.example](file:///d:/Androidcar/backend-supabase/.env.example) (`SUPABASE_URL`, `SUPABASE_SERVICE_ROLE_KEY`, `RS256_PRIVATE_KEY`, `VIETQR_BANK_ID`, `VIETQR_ACCOUNT_NO`, `VIETQR_WEBHOOK_SECRET`).
3. Deploy 4 Edge Functions (`activate-trial`, `create-vietqr`, `vietqr-webhook`, `redeem-gift-code`) bằng lệnh `supabase functions deploy`.

---

## 2. Cập nhật dữ liệu Camera phạt nguội (`/scripts`)
- Để tải toàn bộ dữ liệu camera từ OpenStreetMap Việt Nam và đóng gói lại `cameras_encrypted.db` vào `assets/`:
  ```bash
  cd scripts
  pip install -r requirements.txt
  python build_camera_db.py
  ```

---

## 3. Các bước xuất file `app-release.apk` trên Android Studio
1. Mở **Android Studio** > **Open** > chọn thư mục `android-app`.
2. Đảm bảo đã cài **Android SDK 34**, **NDK** và **CMake 3.22.1** trong *SDK Manager > SDK Tools*.
3. Chờ Gradle Sync hoàn tất.
4. Chọn menu **Build > Generate Signed Bundle / APK...**
5. Chọn **APK** > **Next** > chọn hoặc tạo mới **Keystore** (`.jks`) > nhập mật khẩu.
6. Chọn Build Variant là **`release`** (đã bật sẵn R8/ProGuard `isMinifyEnabled = true` và `isShrinkResources = true`).
7. Nhấn **Create**. File APK hoàn chỉnh sẽ nằm tại `android-app/app/release/app-release.apk`.

---

## 4. Thiết lập Tính năng Tự động Tra cứu Phạt nguội (Nâng cấp)
1. **Chạy SQL Migration 002:** Mở **Supabase SQL Editor**, chạy nội dung file [002_traffic_violations.sql](file:///d:/Androidcar/backend-supabase/supabase/migrations/002_traffic_violations.sql) để bổ sung cột biển số xe vào `devices` và tạo bảng `traffic_violations` kèm RLS.
2. **Cấu hình API tra cứu:** Trong Supabase Project Settings > Edge Functions > Secrets, thêm biến `VIOLATION_API_ENDPOINT` (URL API tra cứu phạt nguội / proxy giải Captcha CSGT).
3. **Deploy 2 Edge Functions mới:**
   ```bash
   supabase functions deploy check-violations
   supabase functions deploy ack-violation
   ```
4. **Thiết lập Cron Job hàng ngày trên Supabase:**
   - Vào **Supabase Dashboard > Integrations > Cron** (hoặc dùng `pg_cron` + `pg_net` trong SQL Editor), tạo lịch chạy mỗi ngày 1 lần (ví dụ `0 2 * * *` lúc 02:00 sáng) gọi `POST https://<PROJECT_REF>.supabase.co/functions/v1/check-violations` với header `Authorization: Bearer <SUPABASE_SERVICE_ROLE_KEY>` và body `{}`.

