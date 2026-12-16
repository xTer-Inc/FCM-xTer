<div align="center">
  <img src="app/src/main/res/mipmap-xxxhdpi/ic_launcher.png" width="110" height="110" alt="FCM xTer Logo" />
  <h1>FCM xTer v1.0.1</h1>
  <p><b>Fix thông báo Google Play Services, GPS/Find My Device liên tục, Cập nhật OTA & Tích hợp SetEdit cho Xiaomi (MIUI / HyperOS)</b><br/>
  <i>Google Play Services FCM diagnostics, continuous GPS/Find Hub keep-alive, in-app GitHub OTA updater & built-in SetEdit for Xiaomi China ROMs</i></p>

  <p>
    <img src="https://img.shields.io/badge/Version-1.0.1-00C6FF?style=for-the-badge" />
    <img src="https://img.shields.io/badge/License-100%25%20Free-2EA043?style=for-the-badge" />
    <img src="https://img.shields.io/badge/Android-11%20~%2017-3DDC84?style=for-the-badge&logo=android&logoColor=white" />
    <img src="https://img.shields.io/badge/ROM-HyperOS%20%2F%20MIUI%20China-FF6900?style=for-the-badge&logo=xiaomi&logoColor=white" />
  </p>

  <p><a href="#-tiếng-việt">🇻🇳 Tiếng Việt</a> • <a href="#-english">🇬🇧 English</a></p>
</div>

---

## 🇻🇳 Tiếng Việt

### 💡 Giới thiệu
**FCM xTer v1.0.1** được thiết kế theo triết lý **tinh gọn chuẩn SetEdit**: không yêu cầu ADB/Shizuku, không kích hoạt khóa *Cài đặt bị hạn chế (Restricted settings)* khi cài file APK ngoài, không xung đột với ứng dụng Ngân hàng / VNeID và **0% hao pin nền**. Ứng dụng duy trì kết nối liên tục cho **Google Play Services (FCM)** và **định vị GPS / Trung tâm tìm thiết bị (Find My Device)** qua khóa **`MILLET_NO_RESTRICT_APP`**, tích hợp sẵn **SetEdit**, thanh điều hướng **Liquid Glass trượt kiểu Apple**, và **trình tự động cập nhật OTA qua GitHub Releases**.

### ✨ Tính năng nổi bật (v1.0.1)
* **Thanh điều hướng Liquid Glass trượt kiểu Apple (4 Tab: Trang chủ | SetEdit | Thiết bị | Ủng hộ):** Icon phía trên, tên tab đầy đủ bên dưới không bị cắt chữ; hỗ trợ nhấn giữ và vuốt ngang trực tiếp trên thanh menu để chuyển tab mượt mà kèm phản hồi rung tinh tế.
* **Bảng trạng thái xanh Emerald & kiểm tra chuẩn xác:** Tự động nhận diện `WRITE_SETTINGS`, trạng thái chạy nền không hạn chế pin và `MILLET_NO_RESTRICT_APP` (bao gồm `com.xter.fcmxter`, `com.google.android.gms`, `com.google.android.location` / `com.android.location.fused`).
* **Cập nhật OTA tích hợp sẵn (GitHub Releases):** Tự động kiểm tra phiên bản mới từ GitHub, **tự dọn sạch các file `.apk` cũ** trong bộ nhớ đệm trước khi tải và mở trình cài đặt trực tiếp chỉ với 1 chạm.
* **Mở Chẩn đoán FCM thật (`mtalk.google.com:5228`) & Fix GPS / Find My Device liên tục:** Khởi chạy trực tiếp màn hình **FCM Diagnostics** ẩn bên trong Google Play Services để kiểm tra kết nối `mtalk.google.com` và bảo vệ `gms`, `gsf`, `location.fused`, `apps.adm`.
* **Tích hợp sẵn SetEdit & Hỗ trợ VietQR trực tiếp:** Chỉnh sửa trực tiếp bảng **`System`**, **`Global`**, **`Secure`** ngay trong app, tự động nhận diện 8 ngôn ngữ và chia sẻ mã QR tới ứng dụng ngân hàng / ví điện tử.

### 🚀 Hướng dẫn cài đặt & Sử dụng
1. **Tải & Cài đặt:** Vào mục **Releases** bên cột phải để tải file `FCM-xTer-v1.0.1.apk` và cài lên điện thoại. Những bản sau có thể cập nhật trực tiếp ngay trong tab **Thiết bị -> Kiểm tra cập nhật**.
2. **Cấp quyền cơ bản cho FCM xTer:** Mở app -> bật **Sửa cài đặt hệ thống (Modify system settings)**, **Không hạn chế pin** và **Tự khởi chạy**.
3. **Kiểm tra FCM & Quản lý ứng dụng:** Nhấn **Mở Chẩn đoán FCM (mtalk.google.com)** ở Trang chủ để xem trạng thái `Server: Connected`, tick chọn các gói `com.*` muốn giữ chạy nền, hoặc mở tab **SetEdit** để tinh chỉnh trực tiếp các khóa hệ thống.

---

## 🇬🇧 English

### 💡 Overview
**FCM xTer v1.0.1** follows **SetEdit's clean, non-restricted permission architecture**: zero ADB/Shizuku overhead, no Android sideload "Restricted settings" lock, 100% safe for Banking/e-ID apps, and **0% background battery drain**. It keeps **Google Play Services (FCM)** and **continuous GPS / Find My Device location sharing** alive via **`MILLET_NO_RESTRICT_APP`** (`Settings.System`) while embedding a full **SetEdit** database editor, an **Apple-style slideable Liquid Glass navigation bar**, and an **in-app GitHub OTA auto-updater**.

### ✨ Key Features (v1.0.1)
* **Apple-Style Slideable Liquid Glass Navigation Bar:** Top-icon + full-label vertical tabs (`Home | SetEdit | Device | Donate`) with press-and-slide horizontal gesture switching and subtle haptic feedback.
* **Accurate Protection Dashboard:** Displays an emerald green optimal-protection banner when `WRITE_SETTINGS`, unrestricted background battery, `com.xter.fcmxter`, and GMS + Location packages in `MILLET_NO_RESTRICT_APP` are all verified.
* **Built-In GitHub OTA Auto-Updater:** Checks `releases/latest` on GitHub automatically, cleans up old cached `.apk` files before downloading, and launches Android's package installer in 1 tap.
* **Native `mtalk.google.com:5228` FCM Diagnostics & Built-in SetEdit:** Opens Google Play Services' hidden FCM Diagnostics screen, manages live `com.*` MILLET entries, and edits `System`, `Global`, and `Secure` tables directly.
* **8-Language Auto-Localization & Direct QR Sharing:** Automatically adapts to device `system_locales` across 8 languages and shares QR codes directly to payment apps.

### 🚀 How to Use
1. **Install APK:** Download `FCM-xTer-v1.0.1.apk` from **Releases** (future updates can be installed directly from **Device -> Check for Updates**).
2. **Grant Core Permissions:** Enable **Modify system settings**, **No battery restrictions**, and **Autostart** for FCM xTer.
3. **Verify FCM & Edit System Settings:** Tap **Open FCM Diagnostics (mtalk.google.com)** on the Home tab to verify `Server: Connected`, check `com.*` apps to update `MILLET_NO_RESTRICT_APP`, or use the **SetEdit** tab to inspect and edit system settings.

---

### 🙏 Credits & License
* **Core Concept & Architecture Inspiration:** Inspired by **FCM Guard**, **HHTool** & **SetEdit**.
* **UI Design & Development:** Created by **xTer**.

<div align="center">
  <br/>
  <b>© 2026 xTer. All rights reserved.</b>
</div>
