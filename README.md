<div align="center">
  <img src="app/src/main/res/mipmap-xxxhdpi/ic_launcher.png" width="110" height="110" alt="FCM xTer Logo" />
  <h1>FCM xTer v1.2.16</h1>
  <p><b>AOSP-Safe Startup & Hardenings + SetEdit-Grade Direct Settings.System Engine, Multi-Vector 5/5 HyperOS OS3/OS4 Anti-Strip Persistence, Universal Chinese ROM Suite & Markdown OTA</b><br/>
  <i>Safe post-frame permission gating on AOSP & Pixel emulators, resolveActivity-guarded HyperOS unified permission sheet on Xiaomi/Redmi devices, multi-vector atomic writes, 250ms anti-strip verification with Shizuku/ADB 1-tap sheet, and 3-stage FCM Reconnect Engine</i></p>

  <p>
    <img src="https://img.shields.io/badge/Version-1.2.16-00C6FF?style=for-the-badge" />
    <img src="https://img.shields.io/badge/License-100%25%20Free-2EA043?style=for-the-badge" />
    <img src="https://img.shields.io/badge/Android-11%20~%2017-3DDC84?style=for-the-badge&logo=android&logoColor=white" />
    <img src="https://img.shields.io/badge/ROM-HyperOS%20%7C%20OriginOS%20%7C%20ColorOS-FF6900?style=for-the-badge&logo=android&logoColor=white" />
  </p>

  <p><a href="#-tiếng-việt">🇻🇳 Tiếng Việt</a> • <a href="#-english">🇬🇧 English</a></p>
</div>

---

## 🇻🇳 Tiếng Việt

### 💡 Giới thiệu
**FCM xTer v1.2.16** nâng cấp độ ổn định tuyệt đối trên cả **ROM Trung Quốc (Xiaomi HyperOS, Vivo/iQOO OriginOS, OPPO ColorOS, Realme UI)** lẫn **Android thuần (AOSP / Google Pixel Emulator)**, kết hợp động cơ **SetEdit-grade direct `Settings.System` database engine** và **multi-vector anti-strip persistence (`5/5` GMS & Location)**.

### ✨ Tính năng nổi bật (v1.2.16)
* **Khởi chạy an toàn tuyệt đối trên AOSP & Google Android Emulator:**
  * Dời hộp thoại xin quyền lần đầu ra sau frame Compose đầu tiên (`window.decorView.post`), lọc đúng quyền runtime Android theo API Level, chỉ thêm `GET_INSTALLED_APPS` và mở `PermissionsEditorActivity` trên thiết bị Xiaomi/Redmi/POCO có Activity tương ứng (`resolveActivity != null`).
  * Bọc an toàn mọi thao tác `ContentResolver` (`update`, `insert`, `query`, `call`), đăng ký `ContentObserver`, và khởi tạo `startForegroundService` / `startForeground` trong `FcmKeepAliveService` chống `SecurityException`, `NullPointerException`, và `ForegroundServiceStartNotAllowedException`.
* **Động cơ `SetEdit`-grade `Settings.System` & Đa vector nguyên tử (Multi-Vector Write):**
  1. **Vector A (SetEdit ContentProvider):** Giao tiếp trực tiếp với URI `content://settings/system` (`update` / `insert`).
  2. **Vector B (Framework API & Provider Call):** Gọi đồng thời `Settings.System.putString` và `ContentResolver.call("PUT_system")`.
  3. **Vector C (Xiaomi PowerKeeper Whitelist Sync):** Đồng bộ vào `content://com.miui.powerkeeper.configure/userTable` khi provider tồn tại trên HyperOS/MIUI.
* **Xác thực chống tước đoạt 250ms & Bảng chẩn đoán Shizuku/ADB 1 chạm:**
  * Kiểm tra đọc lại sau 250ms; nếu HyperOS OS4 lọc gói hệ thống (`< 5/5`), tự động ghi lại lần 2, kích hoạt Shizuku (`uid 2000`) nếu đã cấp quyền, hoặc hiển thị bảng chẩn đoán với 3 nút: **"Chạy qua Shizuku"**, **"Mở app Shizuku"**, và **"Copy lệnh ADB (1 dòng)"**.
* **Động cơ đa ROM Trung Quốc, Động cơ đánh thức FCM 3 tầng (VPN pulse 600ms) & Cửa sổ OTA Markdown.**

### 🚀 Hướng dẫn cài đặt & Sử dụng
1. **Tải & Cài đặt:** Tải `FCM-xTer-v1.2.16.apk` trong mục **Releases** (hoặc cập nhật OTA trực tiếp).
2. **Cấp quyền 1 lần:** Trên Xiaomi/HyperOS, gạt bật quyền trong bảng gộp Bảo mật HyperOS lúc mở lần đầu (hoặc qua nút **"Cấp Full Quyền Hệ Thống (1 Chạm)"** trong tab Thiết bị).
3. **Kiểm tra & Đánh thức FCM:** Quay về Trang chủ xác nhận **Đã bảo vệ • Đủ 5/5 gói GMS & Location** và nhấn **Gửi nhịp tim FCM (Wake)**.

---

## 🇬🇧 English

### 💡 Overview
**FCM xTer v1.2.16** delivers rock-solid startup stability across both **Chinese OEM ROMs (HyperOS, OriginOS, ColorOS, Realme UI)** and **AOSP / Google Pixel Emulators**, powered by a **SetEdit-grade direct `Settings.System` engine** with **multi-vector anti-strip persistence (`5/5` GMS & Location)**.

### ✨ Key Features (v1.2.16)
* **AOSP / Google Emulator Startup Hardening:**
  * Defers first-launch runtime permission requests until after the first Compose frame (`window.decorView.post`), filters Android runtime permissions per API level, gates `GET_INSTALLED_APPS` and MIUI `PermissionsEditorActivity` strictly to Xiaomi/Redmi/POCO devices where `resolveActivity != null`, and falls back safely.
  * Guards all `ContentResolver` operations (`update`, `insert`, `query`, `call`), `ContentObserver` registrations, and `FcmKeepAliveService` `startForegroundService` / `startForeground` calls against `SecurityException`, `NullPointerException`, and `ForegroundServiceStartNotAllowedException`.
* **SetEdit-Grade Direct `Settings.System` & Multi-Vector Atomic Writes:**
  1. **Vector A:** Direct `content://settings/system` ContentProvider `update`/`insert`.
  2. **Vector B:** Framework `Settings.System.putString` and Provider `PUT_system` call.
  3. **Vector C:** Xiaomi PowerKeeper userTable synchronization (verified via `resolveContentProvider`).
* **250ms Anti-Strip Verification & 1-Tap Shizuku/ADB Diagnostic Sheet:**
  * Automated 250ms read-back check re-asserts the whitelist and leverages Shizuku (`uid 2000`) or presents a 3-button diagnostic bottom sheet (**Run via Shizuku**, **Open Shizuku App**, **Copy ADB Command (1-Line)**) if HyperOS OS4 strips protected packages.
* **Universal Chinese ROM Engine, 3-Stage FCM Reconnect Engine & Markdown OTA Modal.**

### 🚀 How to Use
1. **Install APK:** Download `FCM-xTer-v1.2.16.apk` from **Releases** (or update via OTA).
2. **Grant Permissions Once:** Complete the first-launch permission sheet (or tap **"Grant Full System Permissions (1-Tap)"** in Device).
3. **Verify & Wake FCM:** Return to Home to verify **Protected • 5/5 GMS & Location** and tap **Send FCM Heartbeat (Wake)**.

---

### 🙏 Credits & License
- **Core Concept & Architecture Inspiration:** Inspired by **FCM Guard** & **SetEdit**.
* **UI Design & Development:** Created by **xTer**.

<div align="center">
  <br/>
  <b>© 2026 xTer. All rights reserved.</b>
</div>
