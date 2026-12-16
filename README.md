<div align="center">
  <img src="app/src/main/res/mipmap-xxxhdpi/ic_launcher.png" width="110" height="110" alt="FCM xTer Logo" />
  <h1>FCM xTer v1.2.17</h1>
  <p><b>Legacy <code>targetSdk = 22</code> HyperOS Self-Write Engine + <code>ScreenReceiver</code> Auto-Heal (<code>USER_PRESENT</code> & <code>BOOT_COMPLETED</code>), SetEdit-Grade <code>Settings.System</code> Engine, 5/5 GMS & Location Persistence, Universal Chinese ROM Suite & Markdown OTA</b><br/>
  <i>Automatic first-launch HyperOS unified permission sheet via <code>targetSdk = 22</code> without Shizuku or ADB, crash-free AOSP/Pixel startup, <code>ScreenReceiver</code> unlock/boot auto-heal, 250ms anti-strip verification, and 3-stage FCM Reconnect Engine</i></p>

  <p>
    <img src="https://img.shields.io/badge/Version-1.2.17-00C6FF?style=for-the-badge" />
    <img src="https://img.shields.io/badge/License-100%25%20Free-2EA043?style=for-the-badge" />
    <img src="https://img.shields.io/badge/Android-11%20~%2017-3DDC84?style=for-the-badge&logo=android&logoColor=white" />
    <img src="https://img.shields.io/badge/ROM-HyperOS%20%7C%20OriginOS%20%7C%20ColorOS-FF6900?style=for-the-badge&logo=android&logoColor=white" />
  </p>

  <p><a href="#-tiếng-việt">🇻🇳 Tiếng Việt</a> • <a href="#-english">🇬🇧 English</a></p>
</div>

---

## 🇻🇳 Tiếng Việt

### 💡 Giới thiệu
**FCM xTer v1.2.17** áp dụng cơ chế **`targetSdk = 22`** kết hợp bộ quyền tinh gọn và **`ScreenReceiver` (`USER_PRESENT` & `BOOT_COMPLETED`)**, giúp **Xiaomi HyperOS** tự hiển thị bảng cấp quyền gộp ngay lần mở đầu tiên và tự khóa chặt **5/5 gói GMS & Vị trí** trong `MILLET_NO_RESTRICT_APP` mà **không cần Shizuku hay ADB**, đồng thời giữ ổn định tuyệt đối trên **OriginOS, ColorOS, Realme UI** và **AOSP / Google Pixel Emulator**.

### ✨ Tính năng nổi bật (v1.2.17)
* **Cơ chế `targetSdk = 22` & Bảng quyền HyperOS tự động (Zero Shizuku / Zero ADB):**
  * Cấu hình `targetSdk = 22` cùng bộ quyền chuẩn (`WRITE_SETTINGS`, `WRITE_SECURE_SETTINGS`, `FOREGROUND_SERVICE`, `RECEIVE_BOOT_COMPLETED`, `READ_EXTERNAL_STORAGE`, `WRITE_EXTERNAL_STORAGE`, `INSTALL_SHORTCUT`) để HyperOS tự kích hoạt bảng cấp quyền gộp và mở khóa ghi `Settings.System`.
  * Gỡ bỏ lệnh tự mở `PermissionsEditorActivity` trong `MainActivity.onCreate()`, đảm bảo không bao giờ văng app trên AOSP / Google Android Emulator (vẫn bảo vệ bằng `isXiaomi && resolveActivity != null` khi mở thủ công).
* **`ScreenReceiver` tự chữa lành khi mở khóa & khởi động (`USER_PRESENT` & `BOOT_COMPLETED`):**
  * Tự động âm thầm gọi `SetEditSettingsHelper.writeMilletWhitelist(...)` mỗi khi bật sáng/mở khóa màn hình hoặc khởi động lại thiết bị, đảm bảo `MILLET_NO_RESTRICT_APP` luôn đủ 5/5 gói (`com.xter.fcmxter,com.google.android.gms,com.google.android.gms.persistent,com.google.android.gsf,com.google.android.location,com.android.location.fused`).
* **Động cơ `SetEdit`-grade `Settings.System`, Bảng chẩn đoán dự phòng, Động cơ đa ROM Trung Quốc, Đánh thức FCM 3 tầng (VPN pulse 600ms) & Cửa sổ OTA Markdown.**

### 🚀 Hướng dẫn cài đặt & Sử dụng
1. **Tải & Cài đặt:** Tải `FCM-xTer-v1.2.17.apk` trong mục **Releases** (hoặc cập nhật OTA trực tiếp).
2. **Cấp quyền 1 lần:** Trên Xiaomi/HyperOS, bật các quyền trên bảng gộp HyperOS tự hiện ra khi mở app lần đầu.
3. **Kiểm tra & Đánh thức FCM:** Xác nhận **Đã bảo vệ • Đủ 5/5 gói GMS & Location** tại Trang chủ và nhấn **Gửi nhịp tim FCM (Wake)**.

---

## 🇬🇧 English

### 💡 Overview
**FCM xTer v1.2.17** adopts **`targetSdk = 22`** with a lean manifest permission set and **`ScreenReceiver` (`USER_PRESENT` & `BOOT_COMPLETED`)**, enabling **Xiaomi HyperOS** to present its native unified full-permission sheet automatically on first launch and lock **5/5 GMS & Location packages** in `MILLET_NO_RESTRICT_APP` **without Shizuku or ADB**, while running cleanly across **OriginOS, ColorOS, Realme UI**, and **AOSP / Google Pixel Emulators**.

### ✨ Key Features (v1.2.17)
* **`targetSdk = 22` Legacy `WRITE_SETTINGS` & Automatic HyperOS Sheet:**
  * Uses `targetSdk = 22` with the lean permission set (`WRITE_SETTINGS`, `WRITE_SECURE_SETTINGS`, `FOREGROUND_SERVICE`, `RECEIVE_BOOT_COMPLETED`, `READ_EXTERNAL_STORAGE`, `WRITE_EXTERNAL_STORAGE`, `INSTALL_SHORTCUT`) so HyperOS automatically surfaces the full unified permission sheet on first launch and permits direct `Settings.System` writes.
  * Removes forced `PermissionsEditorActivity` launches from `MainActivity.onCreate()` for crash-free startup on AOSP emulators (manual triggers remain strictly guarded by `isXiaomi && resolveActivity != null` + `try-catch`).
* **`ScreenReceiver` Auto-Heal (`USER_PRESENT` & `BOOT_COMPLETED`):**
  * Silently invokes `SetEditSettingsHelper.writeMilletWhitelist(...)` on every screen unlock and device reboot to keep `MILLET_NO_RESTRICT_APP` locked at 5/5 (`com.xter.fcmxter,com.google.android.gms,com.google.android.gms.persistent,com.google.android.gsf,com.google.android.location,com.android.location.fused`).
* **SetEdit-Grade `Settings.System` Multi-Vector Engine, 250ms Anti-Strip Verification, Universal Chinese ROM Engine, 3-Stage FCM Reconnect Engine & Markdown OTA Modal.**

### 🚀 How to Use
1. **Install APK:** Download `FCM-xTer-v1.2.17.apk` from **Releases** (or update via OTA).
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
