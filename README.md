<div align="center">
  <img src="app/src/main/res/mipmap-xxxhdpi/ic_launcher.png" width="110" height="110" alt="FCM xTer Logo" />
  <h1>FCM xTer v1.2.23</h1>
  <p><b>Fix thông báo ROM China • Fix China ROM Notifications</b><br/>
  <i>iOS Liquid Glass Magnifying Lens • Firebase Cloud &amp; Google Sign-In • DevCheck Hardware Sync • 5/5 GMS Keep-Alive</i></p>

  <p>
    <img src="https://img.shields.io/badge/Version-1.2.23-00C6FF?style=for-the-badge" />
    <img src="https://img.shields.io/badge/License-100%25%20Free-2EA043?style=for-the-badge" />
    <img src="https://img.shields.io/badge/Android-11%20~%2017-3DDC84?style=for-the-badge&logo=android&logoColor=white" />
    <img src="https://img.shields.io/badge/ROM-HyperOS%20%7C%20OriginOS%20%7C%20ColorOS-FF6900?style=for-the-badge&logo=android&logoColor=white" />
  </p>

  <p><a href="#-tiếng-việt">🇻🇳 Tiếng Việt</a> • <a href="#-english-us">🇺🇸 English (US)</a></p>
</div>

---

## 🇻🇳 Tiếng Việt

### 💡 Giới thiệu
**FCM xTer v1.2.23** là công cụ **Fix thông báo ROM China** chuyên sâu (Xiaomi/Redmi HyperOS, Vivo/iQOO OriginOS, OPPO/OnePlus/Realme ColorOS), giữ nhịp kết nối `mtalk.google.com:5228` **không cần Root, Shizuku hay ADB**, nay tích hợp thêm **Đăng nhập Google, đồng bộ thiết bị DevCheck, kiểm soát phê duyệt từ xa và cập nhật bắt buộc OTA**.

### ✨ Tính năng nổi bật (v1.2.23)
* **Đăng nhập Google & Quản lý theo `deviceId`:** Xác thực qua Jetpack Credential Manager & Firebase Auth, đồng bộ duy nhất theo `deviceId` (không tạo bản ghi trùng khi đổi tài khoản) cùng đầy đủ thông số phần cứng & màn hình chuẩn DevCheck.
* **Tab `Hồ sơ` mới (với Ủng hộ & Pháp lý):** Hiển thị hồ sơ Google, sao chép `deviceId`, thông số phần cứng DevCheck, mục Ủng hộ nguyên bản (`qr_bank.png`), thông tin phần mềm (`xTer-Inc`) và Chính sách / Điều khoản.
* **Cổng Phê duyệt / Cấm & Cập nhật bắt buộc từ xa:** Kiểm tra trạng thái thiết bị (`approved`, `pending_approval`, `banned`, `deleted`) và phiên bản tối thiểu (`app_config/update`) mỗi khi mở hoặc quay lại ứng dụng.
* **Tối ưu đa ROM thông minh (`Xiaomi` vs `OriginOS / ColorOS`) & Thấu kính Liquid Glass:** Giữ nguyên 100% logic `MILLET_NO_RESTRICT_APP` cho Xiaomi, Keep-Alive theo ROM cho OriginOS/ColorOS, bảo vệ VPN ngoài đang chạy và thanh điều hướng giọt nước `60Hz–144Hz`.

### 🚀 Hướng dẫn sử dụng
1. **Cài đặt:** Tải `FCM-xTer-v1.2.23.apk` từ mục **Releases** (hoặc cập nhật OTA trong app).
2. **Đăng nhập Google:** Đăng nhập bằng tài khoản Google khi mở app lần đầu để kích hoạt bảo vệ & đồng bộ thiết bị.
3. **Cấp quyền & Kích hoạt:** Xác nhận trạng thái **Đã bảo vệ • 5/5** và nhấn **Gửi nhịp tim FCM (Wake)**.

---

## 🇺🇸 English (US)

### 💡 Overview
**FCM xTer v1.2.23** is a dedicated **Fix China ROM Notifications** suite for Xiaomi/Redmi HyperOS, Vivo/iQOO OriginOS, and OPPO/OnePlus/Realme ColorOS, keeping `mtalk.google.com:5228` push connections alive with **zero Root, Shizuku, or ADB**, enhanced with **Firebase Google Sign-In, DevCheck hardware telemetry, remote device approval/ban control, and mandatory OTA updates**.

### ✨ Key Features (v1.2.23)
* **Mandatory Google Sign-In & Unique `deviceId` Sync:** Authenticates via Jetpack Credential Manager & Firebase Auth, keying devices strictly by hardware `deviceId` (preventing duplicates when switching accounts) with full DevCheck-style hardware specs.
* **New `Profile` Tab (`Hồ sơ`):** Combines Google user card & sign-out, DevCheck device telemetry, preserved Donation & VietQR card, Software Info (`xTer-Inc`), and Privacy / Terms / OSS Licenses dialogs.
* **Device Approval/Ban Gate & Remote Force Update:** Enforces `access_control/{deviceId}` status (`approved`, `pending_approval`, `banned`, `deleted`) and remote `app_config/update` minimum version checks on launch and resume.
* **ROM-Aware Keep-Alive & Liquid Glass Lens:** Preserves 100% of v1.2.22 Xiaomi `MILLET_NO_RESTRICT_APP`, OriginOS/ColorOS Keep-Alive shortcuts, VPN-safe FCM wake, and the `60Hz–144Hz` magnifying water-drop bottom bar.

### 🚀 Quick Start
1. **Install:** Download `FCM-xTer-v1.2.23.apk` from **Releases** (or update directly via in-app OTA).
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
