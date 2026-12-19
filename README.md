<div align="center">
  <img src="app/src/main/res/mipmap-xxxhdpi/ic_launcher.png" width="110" height="110" alt="FCM xTer Logo" />
  <h1>FCM xTer v1.2.277</h1>
  <p><b>Fix thông báo ROM China • Fix China ROM Notifications</b><br/>
  <i>iOS Liquid Glass Magnifying Lens • Admin Inbox &amp; Approval Gate • DevCheck &amp; Location Sync • 5/5 GMS Keep-Alive</i></p>

  <p>
    <img src="https://img.shields.io/badge/Version-1.2.277-00C6FF?style=for-the-badge" />
    <img src="https://img.shields.io/badge/License-100%25%20Free-2EA043?style=for-the-badge" />
    <img src="https://img.shields.io/badge/Android-11%20~%2017-3DDC84?style=for-the-badge&logo=android&logoColor=white" />
    <img src="https://img.shields.io/badge/ROM-HyperOS%20%7C%20OriginOS%20%7C%20ColorOS-FF6900?style=for-the-badge&logo=android&logoColor=white" />
  </p>

  <p><a href="#-tiếng-việt">🇻🇳 Tiếng Việt</a> • <a href="#-english-us">🇺🇸 English (US)</a></p>
</div>

---

## 🇻🇳 Tiếng Việt

### 💡 Giới thiệu
**FCM xTer v1.2.277** là công cụ **Fix thông báo ROM China** chuyên sâu (Xiaomi/Redmi HyperOS, Vivo/iQOO OriginOS, OPPO/OnePlus/Realme ColorOS), giữ nhịp kết nối `mtalk.google.com:5228` **không cần Root, Shizuku hay ADB**, tích hợp **Phê duyệt thiết bị & Hòm thư Admin trực tiếp, Chuông thông báo 2 tab, nhận diện model vùng China/Global, thông số SoC/HyperOS/Vị trí chính xác và cập nhật bắt buộc OTA theo flavor**.

### ✨ Tính năng nổi bật (v1.2.277)
* **Phê duyệt thiết bị & Hòm thư Admin (`access_control/{deviceId}`):** Thiết bị mới tự đăng ký trạng thái chờ duyệt kèm model vùng (`Xiaomi 15 Pro (China)` / `Global`), hiển thị khung **Hòm thư Admin** ngay tại màn hình chờ và tự động mở khóa khi Admin duyệt.
* **Chuông Thông báo 2 Tab & Nút quay lại iOS 27 Liquid Glass:** Hiển thị biểu tượng Chuông kèm huy hiệu chưa đọc ngay bên trái nút đổi ngôn ngữ, tách riêng **Thông báo chung** và **Thông báo của tôi**.
* **Cấu trúc UI gọn gàng & Chẩn đoán chính xác:** `Trang chủ` hiển thị thông tin tổng quan; `SetEdit` đưa danh sách Auto-Start thành mục mở trang riêng ở đầu trang; `Thiết bị` hợp nhất Chẩn đoán FCM & Thiết lập lần đầu; `Hồ sơ` tổ chức theo hub gọn nhẹ với DevCheck Việt/Anh chuẩn xác (kèm Vị trí, tên SoC thương mại, phiên bản HyperOS đầy đủ).
* **Tối ưu đa ROM (`Xiaomi` vs `OriginOS / ColorOS`) & Thấu kính Liquid Glass:** Giữ nguyên 100% logic `MILLET_NO_RESTRICT_APP` cho Xiaomi, Keep-Alive theo ROM cho OriginOS/ColorOS, bảo vệ VPN ngoài và thanh điều hướng giọt nước `60Hz–144Hz`.

### 🚀 Hướng dẫn sử dụng
1. **Cài đặt:** Tải `FCM-xTer-v1.2.277.apk` (mặc định `targetSdk = 22`) hoặc `FCM-xTer-v1.2.277-android14-compat.apk` (`targetSdk = 24` cho thiết bị Android 14+ / HyperOS 1) từ mục **Releases**.
2. **Đăng nhập & Phê duyệt:** Đăng nhập Google và nhắn trực tiếp qua Hòm thư Admin nếu thiết bị đang chờ phê duyệt.
3. **Cấp quyền & Kích hoạt:** Mở tab **Thiết bị**, xác nhận trạng thái **Đã bảo vệ • 5/5** và nhấn **Gửi nhịp tim FCM (Wake)**.

---

## 🇺🇸 English (US)

### 💡 Overview
**FCM xTer v1.2.277** is a dedicated **Fix China ROM Notifications** suite for Xiaomi/Redmi HyperOS, Vivo/iQOO OriginOS, and OPPO/OnePlus/Realme ColorOS, keeping `mtalk.google.com:5228` push connections alive with **zero Root, Shizuku, or ADB**, enhanced with **Pending Approval & Direct Admin Inbox, a two-tab Notification Bell, China/Global region model detection, accurate SoC/HyperOS/Location telemetry, and flavor-aware mandatory OTA updates**.

### ✨ Key Features (v1.2.277)
* **Pending Approval Gate & Direct Admin Inbox:** New devices auto-register as `pending_approval` with detected region model (`Xiaomi 15 Pro (China)` / `Global`), expose an inline **Admin Inbox** on the lock screen, and unlock in real time upon approval.
* **Two-Tab Notification Bell & iOS 27 Circular Back Navigation:** Placed next to the language toggle with unread badge counts for **General** announcements and **My Messages** with Admin.
* **Refined Navigation & Localized Telemetry:** Info-only `Home`, `Auto-Start` app manager hub at the top of `SetEdit`, unified `FCM Diagnostics` + `Setup` inside `Device`, and a clean `Profile` Hub opening dedicated sub-pages (100% localized VI/EN DevCheck with Location, marketing SoC name, full HyperOS build, Account/Inbox, Flavor-aware OTA Updates, Donate QR, Legal).
* **ROM-Aware Keep-Alive & Liquid Glass Lens:** Preserves 100% of Xiaomi `MILLET_NO_RESTRICT_APP`, OriginOS/ColorOS Keep-Alive shortcuts, VPN-safe FCM wake, and the `60Hz–144Hz` magnifying water-drop bottom bar.

### 🚀 Quick Start
1. **Install:** Download `FCM-xTer-v1.2.277.apk` (default `targetSdk = 22`) or `FCM-xTer-v1.2.277-android14-compat.apk` (`targetSdk = 24` for Android 14+ / HyperOS 1 devices) from **Releases**.
2. **Sign in & Verify:** Sign in with Google and message Admin via the inline inbox if approval is pending.
3. **Protect & Wake:** Open the **Device** tab, confirm **Protected • 5/5 GMS & Location**, and tap **Send FCM Heartbeat**.

---

### 🙏 Credits & License
* **Core Concept & Inspiration:** Inspired by **FCM Guard** & **SetEdit**.
* **UI Design & Engineering:** Created by **xTer-Inc**.

<div align="center">
  <br/>
  <b>© 2026 xTer. All rights reserved.</b>
</div>
