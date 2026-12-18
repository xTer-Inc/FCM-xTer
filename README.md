<div align="center">
  <img src="app/src/main/res/mipmap-xxxhdpi/ic_launcher.png" width="110" height="110" alt="FCM xTer Logo" />
  <h1>FCM xTer v1.2.26</h1>
  <p><b>Fix thông báo ROM China • Fix China ROM Notifications</b><br/>
  <i>iOS Liquid Glass Magnifying Lens • Firebase Cloud &amp; Google Sign-In • DevCheck Hardware Sync • 5/5 GMS Keep-Alive</i></p>

  <p>
    <img src="https://img.shields.io/badge/Version-1.2.26-00C6FF?style=for-the-badge" />
    <img src="https://img.shields.io/badge/License-100%25%20Free-2EA043?style=for-the-badge" />
    <img src="https://img.shields.io/badge/Android-11%20~%2017-3DDC84?style=for-the-badge&logo=android&logoColor=white" />
    <img src="https://img.shields.io/badge/ROM-HyperOS%20%7C%20OriginOS%20%7C%20ColorOS-FF6900?style=for-the-badge&logo=android&logoColor=white" />
  </p>

  <p><a href="#-tiếng-việt">🇻🇳 Tiếng Việt</a> • <a href="#-english-us">🇺🇸 English (US)</a></p>
</div>

---

## 🇻🇳 Tiếng Việt

### 💡 Giới thiệu
**FCM xTer v1.2.26** là công cụ **Fix thông báo ROM China** chuyên sâu (Xiaomi/Redmi HyperOS, Vivo/iQOO OriginOS, OPPO/OnePlus/Realme ColorOS), giữ nhịp kết nối `mtalk.google.com:5228` **không cần Root, Shizuku hay ADB**, nay tích hợp thêm **Đăng nhập Google (ổn định không vòng lặp), đồng bộ thiết bị DevCheck, kiểm soát & đóng băng theo `deviceId` từ xa và cập nhật bắt buộc OTA**.

### ✨ Tính năng nổi bật (v1.2.26)
* **Cổng Cấm / Đóng băng theo `deviceId` thời gian thực:** Áp dụng khóa theo mã phần cứng `deviceId`, tự động dừng mọi dịch vụ chạy nền (`FcmKeepAliveService`, `WorkManager`, `AlarmManager`, `BootReceiver`) và chặn thao tác SetEdit/FCM ngay lập tức khi bị Admin hạn chế.
* **Đăng nhập Google ổn định & Chẩn đoán rõ ràng (`FCMxTerAuth`):** Chỉ kích hoạt khi người dùng bấm nút đăng nhập, chống bấm đúp tái nhập, dừng ngay và hiển thị rõ mã lỗi / gợi ý SHA-1 trong thẻ Liquid Glass khi Play Services hoặc Credential Manager báo lỗi.
* **Đồng bộ theo `deviceId` & Tab `Hồ sơ`:** Đồng bộ duy nhất theo `deviceId`, hiển thị thẻ tài khoản Google, thông số phần cứng DevCheck, mục Ủng hộ nguyên bản (`qr_bank.png`), thông tin phần mềm (`xTer-Inc`) và Chính sách / Điều khoản.
* **Tối ưu đa ROM thông minh (`Xiaomi` vs `OriginOS / ColorOS`) & Thấu kính Liquid Glass:** Giữ nguyên 100% logic `MILLET_NO_RESTRICT_APP` cho Xiaomi, Keep-Alive theo ROM cho OriginOS/ColorOS, bảo vệ VPN ngoài đang chạy và thanh điều hướng giọt nước `60Hz–144Hz`.

### 🚀 Hướng dẫn sử dụng
1. **Cài đặt:** Tải `FCM-xTer-v1.2.26.apk` (mặc định `targetSdk = 22`) hoặc `FCM-xTer-v1.2.26-android14-compat.apk` (`targetSdk = 24` cho thiết bị Android 14+ / HyperOS 1) từ mục **Releases**.
2. **Đăng nhập Google:** Đăng nhập bằng tài khoản Google khi mở app lần đầu để kích hoạt bảo vệ & đồng bộ thiết bị.
3. **Cấp quyền & Kích hoạt:** Xác nhận trạng thái **Đã bảo vệ • 5/5** và nhấn **Gửi nhịp tim FCM (Wake)**.

---

## 🇺🇸 English (US)

### 💡 Overview
**FCM xTer v1.2.26** is a dedicated **Fix China ROM Notifications** suite for Xiaomi/Redmi HyperOS, Vivo/iQOO OriginOS, and OPPO/OnePlus/Realme ColorOS, keeping `mtalk.google.com:5228` push connections alive with **zero Root, Shizuku, or ADB**, enhanced with **loop-free Firebase Google Sign-In, DevCheck hardware telemetry, real-time `deviceId`-bound ban & service freeze, and mandatory OTA updates**.

### ✨ Key Features (v1.2.26)
* **Real-Time `deviceId`-Bound Ban & Service Freeze:** Enforces `access_control/{deviceId}` strictly by hardware `deviceId`, immediately halting all background services (`FcmKeepAliveService`, `WorkManager`, `AlarmManager`, `BootReceiver`) and SetEdit/FCM actions when blocked.
* **Loop-Free Google Sign-In & Clear Diagnostics (`FCMxTerAuth`):** Triggers strictly on explicit button tap, guards re-entrant clicks, stops immediately on cancellation/Play Services errors (`10`/`12500`/`12501`/`GetCredentialException`), and renders exact diagnostics + SHA-1 hint in a Liquid Glass error card.
* **Unique `deviceId` Sync & `Profile` Tab (`Hồ sơ`):** Keys devices strictly by hardware `deviceId` with Google user card, DevCheck telemetry, preserved Donation & VietQR card, Software Info (`xTer-Inc`), and Privacy / Terms / OSS Licenses dialogs.
* **ROM-Aware Keep-Alive & Liquid Glass Lens:** Preserves 100% of Xiaomi `MILLET_NO_RESTRICT_APP`, OriginOS/ColorOS Keep-Alive shortcuts, VPN-safe FCM wake, and the `60Hz–144Hz` magnifying water-drop bottom bar.

### 🚀 Quick Start
1. **Install:** Download `FCM-xTer-v1.2.26.apk` (default `targetSdk = 22`) or `FCM-xTer-v1.2.26-android14-compat.apk` (`targetSdk = 24` for Android 14+ / HyperOS 1 devices) from **Releases**.
2. **Sign in with Google:** Complete Google Sign-In on launch to unlock and sync your device.
3. **Verify & Wake:** Confirm **Protected • 5/5 GMS & Location** on Home and tap **Send FCM Heartbeat**.

---

### 🙏 Credits & License
* **Core Concept & Inspiration:** Inspired by **FCM Guard** & **SetEdit**.
* **UI Design & Engineering:** Created by **xTer-Inc**.

<div align="center">
  <br/>
  <b>© 2026 xTer. All rights reserved.</b>
</div>
