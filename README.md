# Metal Front (Android RTS)

Game chiến thuật thời gian thực 2D góc nhìn từ trên xuống lấy cảm hứng từ *Total Annihilation (1997)*, xây dựng bằng Kotlin và Jetpack Compose.

## Tạo file APK tự động trên GitHub (GitHub Actions)

Dự án đã tích hợp sẵn workflow tại `.github/workflows/build-apk.yml`.

1. Đẩy mã nguồn lên repository GitHub (nhánh `main` hoặc `master`).
2. Vào tab **Actions** trên GitHub → chọn **Build Android APK**.
3. Workflow sẽ tự động chạy (hoặc bấm **Run workflow** để chạy thủ công).
4. Sau khi hoàn tất, cuộn xuống mục **Artifacts** và tải về **`MetalFront-debug-apk`** (bên trong có file `app-debug.apk` cài đặt trực tiếp lên điện thoại Android).

### Build Release APK có ký (Tùy chọn)
Nếu muốn tự động tạo thêm `MetalFront-release-apk`, vào **Settings → Secrets and variables → Actions** trên GitHub và thêm 3 secret sau:
- `KEYSTORE_BASE64`: Chuỗi base64 của file `.jks` (với `keyAlias = "upload"`).
- `STORE_PASSWORD`: Mật khẩu keystore.
- `KEY_PASSWORD`: Mật khẩu key alias `upload`.

## Build APK trên máy tính cá nhân

```bash
# Linux / macOS
chmod +x gradlew
./gradlew assembleDebug

# Windows
gradlew.bat assembleDebug
```

File APK sau khi build nằm tại: `app/build/outputs/apk/debug/app-debug.apk`.
