<div align="center">
  <img src="app/src/main/res/mipmap-xxxhdpi/ic_launcher.png" width="110" height="110" alt="FCM xTer Logo" />
  <h1>FCM xTer v1.2.22</h1>
  <p><b>Fix thông báo ROM China • Fix China ROM Notifications</b><br/>
  <i>iOS Liquid Glass Magnifying Lens • 60Hz–144Hz Zero-Jank UI • 5/5 GMS &amp; Location Keep-Alive • VPN-Safe FCM Wake</i></p>

  <p>
    <img src="https://img.shields.io/badge/Version-1.2.22-00C6FF?style=for-the-badge" />
    <img src="https://img.shields.io/badge/License-100%25%20Free-2EA043?style=for-the-badge" />
    <img src="https://img.shields.io/badge/Android-11%20~%2017-3DDC84?style=for-the-badge&logo=android&logoColor=white" />
    <img src="https://img.shields.io/badge/ROM-HyperOS%20%7C%20OriginOS%20%7C%20ColorOS-FF6900?style=for-the-badge&logo=android&logoColor=white" />
  </p>

  <p><a href="#-tiếng-việt">🇻🇳 Tiếng Việt</a> • <a href="#-english-us">🇺🇸 English (US)</a></p>
</div>

---

## 🇻🇳 Tiếng Việt

### 💡 Giới thiệu
**FCM xTer v1.2.22** là công cụ **Fix thông báo ROM China** chuyên sâu (Xiaomi/Redmi HyperOS, Vivo/iQOO OriginOS, OPPO/OnePlus/Realme ColorOS), giữ nhịp kết nối `mtalk.google.com:5228` với **không cần Root, Shizuku hay ADB**.

### ✨ Tính năng nổi bật (v1.2.22)
* **Tối ưu đa ROM thông minh (`Xiaomi` vs `OriginOS / ColorOS`):** `MILLET_NO_RESTRICT_APP` (`5/5` GMS & Vị trí) chỉ áp dụng riêng cho **Xiaomi/HyperOS**; trên **Vivo/iQOO OriginOS** và **OPPO/OnePlus/Realme ColorOS**, app sử dụng **Keep-Alive nhận diện theo ROM** (`PEM/Keep-Alive`, `Athena/Keep-Alive`) cùng lối tắt Tự khởi chạy / Pin chuẩn từng hệ điều hành và nhắc cấp quyền hệ thống 1 lần không lặp.
* **Thấu kính Giọt nước Liquid Glass (`60Hz–144Hz` không giật lag):** Thanh điều hướng dạng capsule nhấn giữ & kéo trượt thời gian thực (`scaleX ≈ 1.15f`, `scaleY ≈ 1.22f`), tâm trong suốt, viền khúc xạ `EdgeLight`, tự động **phóng đại icon dưới tâm thấu kính** và hỗ trợ **shader AGSL** trên Android 13+ (chỉ chuyển tab khi thả tay).
* **Đánh thức FCM an toàn, không ngắt VPN:** Tự động phát hiện VPN ngoài đang chạy (V2Ray, Xray, Cloudflare WARP, Tailscale...) và bỏ qua xung TUN VPN để kết nối VPN của bạn luôn thông suốt.
* **Trình cập nhật OTA không chặn:** Khắc phục triệt để vòng lặp "Nguồn không rõ" trên HyperOS/Android 14+ và bổ sung nút tải APK trực tiếp qua trình duyệt.

### 🚀 Hướng dẫn sử dụng
1. **Cài đặt:** Tải `FCM-xTer-v1.2.22.apk` từ mục **Releases** (hoặc cập nhật OTA trong app).
2. **Cấp quyền 1 lần:** Bật quyền trên bảng thiết lập HyperOS khi mở app lần đầu.
3. **Kích hoạt & Kiểm tra:** Xác nhận trạng thái **Đã bảo vệ • 5/5** và nhấn **Gửi nhịp tim FCM (Wake)**.

---

## 🇺🇸 English (US)

### 💡 Overview
**FCM xTer v1.2.22** is a dedicated **Fix China ROM Notifications** suite for Xiaomi/Redmi HyperOS, Vivo/iQOO OriginOS, and OPPO/OnePlus/Realme ColorOS, keeping `mtalk.google.com:5228` push connections alive with **zero Root, Shizuku, or ADB**.

### ✨ Key Features (v1.2.22)
* **ROM-Aware Keep-Alive (`Xiaomi` vs `OriginOS / ColorOS`):** `MILLET_NO_RESTRICT_APP` (`5/5` GMS & Location) is strictly scoped to **Xiaomi HyperOS/MIUI**; **Vivo/iQOO OriginOS** and **OPPO/OnePlus/Realme ColorOS** use ROM-aware Keep-Alive (`PEM/Keep-Alive`, `Athena/Keep-Alive`), OEM-specific Autostart/Battery shortcuts, and a non-looping one-time write-settings prompt.
* **Liquid Glass Magnifying Lens (`60Hz–144Hz` Zero-Jank):** Capsule press-and-drag water-drop lens (`scaleX ≈ 1.15f`, `scaleY ≈ 1.22f`) with crystal-clear center, specular `EdgeLight` refraction rim, **dynamic icon magnification under the lens**, and optional Android 13+ AGSL convex shader (GPU draw-phase only, release-to-navigate).
* **VPN-Safe FCM Wake:** Detects active external VPNs (V2Ray, Xray, Cloudflare WARP, Tailscale) via `ConnectivityManager` and skips the local TUN pulse so your active VPN connection is never disconnected.
* **Non-Blocking OTA Installer:** Eliminates the `targetSdk = 22` unknown-sources loop on HyperOS/Android 14+ and provides a direct browser APK download fallback.

### 🚀 Quick Start
1. **Install:** Download `FCM-xTer-v1.2.22.apk` from **Releases** (or update directly via in-app OTA).
2. **Grant Permissions:** Enable the unified HyperOS permission prompt on first launch.
3. **Verify & Wake:** Confirm **Protected • 5/5 GMS & Location** on Home and tap **Send FCM Heartbeat**.

---

### 🙏 Credits & License
* **Core Concept & Inspiration:** Inspired by **FCM Guard** & **SetEdit**.
* **UI Design & Engineering:** Created by **xTer**.

<div align="center">
  <br/>
  <b>© 2026 xTer. All rights reserved.</b>
</div>
