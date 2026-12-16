<div align="center">
  <img src="app/src/main/res/mipmap-xxxhdpi/ic_launcher.png" width="110" height="110" alt="FCM xTer Logo" />
  <h1>FCM xTer v1.2.18</h1>
  <p><b>True Edge-to-Edge Multi-Aspect-Ratio UI (16:9 ~ 21:9, Cutouts & Foldables) + Legacy <code>targetSdk = 22</code> HyperOS Self-Write Engine, <code>ScreenReceiver</code> Auto-Heal, SetEdit-Grade <code>Settings.System</code> Engine & 5/5 GMS Persistence</b><br/>
  <i>Full-bleed <code>shortEdges</code> edge-to-edge rendering, responsive <code>WindowInsets.safeDrawing</code> & <code>imePadding</code> across all Android screen sizes, crisp 2-line FCM 5228 status & non-truncating buttons, unified <code>SansSerif</code> typography, and zero-ADB HyperOS 5/5 keep-alive</i></p>

  <p>
    <img src="https://img.shields.io/badge/Version-1.2.18-00C6FF?style=for-the-badge" />
    <img src="https://img.shields.io/badge/License-100%25%20Free-2EA043?style=for-the-badge" />
    <img src="https://img.shields.io/badge/Android-11%20~%2017-3DDC84?style=for-the-badge&logo=android&logoColor=white" />
    <img src="https://img.shields.io/badge/ROM-HyperOS%20%7C%20OriginOS%20%7C%20ColorOS-FF6900?style=for-the-badge&logo=android&logoColor=white" />
  </p>

  <p><a href="#-tiếng-việt">🇻🇳 Tiếng Việt</a> • <a href="#-english">🇬🇧 English</a></p>
</div>

---

## 🇻🇳 Tiếng Việt

### 💡 Giới thiệu
**FCM xTer v1.2.18** nâng cấp toàn diện giao diện **tràn viền thực sự (`edge-to-edge` / `shortEdges` / `max_aspect 3.5`)** tương thích hoàn hảo mọi tỷ lệ màn hình Android (16:9, 18:9, 19.5:9, 20:9, 21:9, nốt ruồi, tai thỏ, màn hình gập) đồng thời giữ nguyên cơ chế **`targetSdk = 22`**, **`ScreenReceiver`** và động cơ **`SetEditSettingsHelper` 5/5 GMS & Vị trí** không cần Shizuku hay ADB trên HyperOS.

### ✨ Tính năng nổi bật (v1.2.18)
* **Hiển thị tràn viền & Tương thích mọi kích thước màn hình (`WindowInsets` & `shortEdges`):**
  * Khai báo `android.max_aspect = 3.5`, `resizeableActivity = true`, `windowLayoutInDisplayCutoutMode = shortEdges`, thanh trạng thái & điều hướng trong suốt cùng `enableEdgeToEdge()` / `WindowCompat.setDecorFitsSystemWindows(window, false)`.
  * Áp dụng `WindowInsets.safeDrawing` cho thanh tiêu đề và thanh điều hướng nổi, cộng thêm `imePadding()` và khoảng đệm đáy động (`112.dp + navBar`) giúp ô tìm kiếm ứng dụng không bao giờ bị che bởi thanh điều hướng hay bàn phím.
  * Tối ưu chip **FCM 5228** 2 dòng (`11.5.sp`), nút **Tự khởi chạy** & **Pin GMS** không cắt chữ `...` trên màn hình 360dp, và ép kiểu chữ `FontFamily.SansSerif` đồng nhất trên HyperOS, OriginOS, ColorOS, One UI và AOSP.
* **Cơ chế `targetSdk = 22`, `ScreenReceiver` (`USER_PRESENT` & `BOOT_COMPLETED`), Động cơ `SetEditSettingsHelper` 5/5, Động cơ đa ROM Trung Quốc, Đánh thức FCM 3 tầng & OTA Markdown.**

### 🚀 Hướng dẫn cài đặt & Sử dụng
1. **Tải & Cài đặt:** Tải `FCM-xTer-v1.2.18.apk` trong mục **Releases** (hoặc cập nhật OTA trực tiếp).
2. **Cấp quyền 1 lần:** Trên Xiaomi/HyperOS, bật các quyền trên bảng gộp HyperOS tự hiện ra khi mở app lần đầu.
3. **Kiểm tra & Đánh thức FCM:** Xác nhận **Đã bảo vệ • Đủ 5/5 gói GMS & Location** tại Trang chủ và nhấn **Gửi nhịp tim FCM (Wake)**.

---

## 🇬🇧 English

### 💡 Overview
**FCM xTer v1.2.18** delivers true **full-bleed edge-to-edge rendering (`shortEdges` / `max_aspect 3.5`)** tuned for every Android aspect ratio (16:9, 18:9, 19.5:9, 20:9, 21:9, punch-holes, notches, and foldables), while preserving the **`targetSdk = 22`** legacy `Settings.System` mechanism, **`ScreenReceiver`**, and **5/5 GMS & Location** persistence without Shizuku or ADB on HyperOS.

### ✨ Key Features (v1.2.18)
* **Universal Edge-to-Edge & Adaptive Layout:**
  * Configures `android.max_aspect = 3.5`, `resizeableActivity = true`, `windowLayoutInDisplayCutoutMode = shortEdges`, transparent system bars, `enableEdgeToEdge()`, and `WindowCompat.setDecorFitsSystemWindows(window, false)`.
  * Uses `WindowInsets.safeDrawing` on the top header and floating bottom bar plus `imePadding()` and dynamic bottom padding (`112.dp + navBar`) so cutouts, gesture bars, and keyboards never obscure controls or search fields.
  * Formats the **FCM 5228** chip cleanly on 2 lines (`11.5.sp`), keeps **Autostart** & **GMS Battery** side-by-side buttons free of ellipsis on 360dp phones, and enforces `FontFamily.SansSerif` across all OEM ROMs.
* **Preserved v1.2.17 Core:** `targetSdk = 22` automatic HyperOS permission sheet, `ScreenReceiver` (`USER_PRESENT` & `BOOT_COMPLETED`), SetEdit-grade multi-vector engine, Universal Chinese ROM engine, 3-stage FCM Reconnect Engine, and Markdown OTA modal.

### 🚀 How to Use
1. **Install APK:** Download `FCM-xTer-v1.2.18.apk` from **Releases** (or update via OTA).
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
