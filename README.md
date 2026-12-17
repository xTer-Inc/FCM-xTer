<div align="center">
  <img src="app/src/main/res/mipmap-xxxhdpi/ic_launcher.png" width="110" height="110" alt="FCM xTer Logo" />
  <h1>FCM xTer v1.2.19</h1>
  <p><b>Non-Blocking OTA Installer (Fixes <code>targetSdk = 22</code> Unknown Sources Loop on HyperOS/Android 14+) + Direct Browser Download Fallback, True Edge-to-Edge UI & 5/5 GMS Persistence</b><br/>
  <i>One-time unknown sources prompt session tracking, non-blocking direct APK package installer invocation, secondary browser download option, full-bleed edge-to-edge rendering, <code>ScreenReceiver</code> auto-heal, and zero-ADB HyperOS keep-alive</i></p>

  <p>
    <img src="https://img.shields.io/badge/Version-1.2.19-00C6FF?style=for-the-badge" />
    <img src="https://img.shields.io/badge/License-100%25%20Free-2EA043?style=for-the-badge" />
    <img src="https://img.shields.io/badge/Android-11%20~%2017-3DDC84?style=for-the-badge&logo=android&logoColor=white" />
    <img src="https://img.shields.io/badge/ROM-HyperOS%20%7C%20OriginOS%20%7C%20ColorOS-FF6900?style=for-the-badge&logo=android&logoColor=white" />
  </p>

  <p><a href="#-tiếng-việt">🇻🇳 Tiếng Việt</a> • <a href="#-english">🇬🇧 English</a></p>
</div>

---

## 🇻🇳 Tiếng Việt

### 💡 Giới thiệu
**FCM xTer v1.2.19** khắc phục triệt để vòng lặp vô hạn `"Cài đặt ứng dụng không rõ nguồn gốc"` (`ACTION_MANAGE_UNKNOWN_APP_SOURCES`) do `targetSdk = 22` trên HyperOS / Android 14+, đồng thời bổ sung nút **"Tải APK qua trình duyệt"** và giữ nguyên mọi ưu điểm tràn viền, `ScreenReceiver` (`USER_PRESENT`, `BOOT_COMPLETED`), cùng động cơ `SetEditSettingsHelper` 5/5 GMS & Vị trí.

### ✨ Tính năng nổi bật (v1.2.19)
* **Khắc phục triệt để vòng lặp OTA Unknown Sources:**
  * Theo dõi phiên nhắc nhở qua `SharedPreferences` (`ota_unknown_source_prompted_v1219`). Sau lần hướng dẫn đầu tiên đến cài đặt nguồn không rõ, các lần bấm cài đặt tiếp theo sẽ **không bị chặn** mà chuyển thẳng đến trình cài đặt gói tin hệ thống (`ACTION_VIEW`).
  * Bổ sung nút **"Tải APK qua trình duyệt"** ngay trong hộp thoại OTA để mở link tải GitHub Release trực tiếp qua trình duyệt/trình quản lý file.
* **Giữ nguyên v1.2.18:** Giao diện tràn viền `edge-to-edge` (`shortEdges`, `max_aspect 3.5`), `targetSdk = 22`, `ScreenReceiver`, `SetEditSettingsHelper` 5/5, Động cơ đa ROM Trung Quốc, Đánh thức FCM 3 tầng và OTA Markdown.

### 🚀 Hướng dẫn cài đặt & Sử dụng
1. **Tải & Cài đặt:** Tải `FCM-xTer-v1.2.19.apk` trong mục **Releases** (hoặc cập nhật OTA trực tiếp).
2. **Cấp quyền 1 lần:** Trên Xiaomi/HyperOS, bật các quyền trên bảng gộp HyperOS tự hiện ra khi mở app lần đầu.
3. **Kiểm tra & Đánh thức FCM:** Xác nhận **Đã bảo vệ • Đủ 5/5 gói GMS & Location** tại Trang chủ và nhấn **Gửi nhịp tim FCM (Wake)**.

---

## 🇬🇧 English

### 💡 Overview
**FCM xTer v1.2.19** completely eliminates the infinite `"Install unknown apps"` OTA loop caused by `targetSdk = 22` on HyperOS / Android 14+, adds a secondary **"Download APK via Browser"** option in the OTA dialog, and preserves all true edge-to-edge UI, `ScreenReceiver` auto-heal, and 5/5 GMS persistence features.

### ✨ Key Features (v1.2.19)
* **Non-Blocking OTA Installer & Session Tracking:**
  * Tracks unknown source prompts via `SharedPreferences` (`ota_unknown_source_prompted_v1219`). On retry, it bypasses stale `canRequestPackageInstalls()` checks and immediately launches the system package installer.
  * Adds a clean **"Download APK via Browser"** button in the OTA Modal Dialog as an instant fallback.
* **Preserved v1.2.18 Core:** Edge-to-edge layout (`shortEdges`, `max_aspect 3.5`), `targetSdk = 22`, `ScreenReceiver` (`USER_PRESENT`, `BOOT_COMPLETED`), `SetEditSettingsHelper` 5/5 GMS & Location, and Markdown OTA modal.

### 🚀 How to Use
1. **Install APK:** Download `FCM-xTer-v1.2.19.apk` from **Releases** (or update via OTA).
2. **Grant Permissions Once:** Accept the automatic HyperOS unified permission sheet on first launch.
3. **Verify & Wake FCM:** Confirm **Protected • 5/5 GMS & Location** on Home and tap **Send FCM Heartbeat (Wake)**.

---

### 🙏 Credits & License
- **Core Concept & Architecture Inspiration:** Inspired by **FCM Guard** & **SetEdit**.
* **UI Design & Development:** Created by **xTer**.

<div align="center">
  <br/>
  <b>© 2026 xTer. All rights reserved.</b>
</div>
