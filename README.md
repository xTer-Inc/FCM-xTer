<div align="center">
  <img src="app/src/main/res/mipmap-xxxhdpi/ic_launcher.png" width="110" height="110" alt="FCM xTer Logo" />
  <h1>FCM xTer v1.1.26</h1>
  <p><b>Bộ giữ nhịp FCM (`mtalk.google.com:5228`) & GPS/Find Hub toàn diện cho ROM Trung Quốc (Xiaomi HyperOS, Vivo/iQOO OriginOS, OPPO ColorOS, Realme UI)</b><br/>
  <i>Universal Chinese ROM FCM & Location Keep-Alive Suite with 12-package HyperOS MILLET + Location Fused fix, OriginOS PEM & ColorOS Athena shortcuts, 3-stage Zero-Root FCM Reconnect Engine, and Markdown OTA updater</i></p>

  <p>
    <img src="https://img.shields.io/badge/Version-1.1.26-00C6FF?style=for-the-badge" />
    <img src="https://img.shields.io/badge/License-100%25%20Free-2EA043?style=for-the-badge" />
    <img src="https://img.shields.io/badge/Android-11%20~%2017-3DDC84?style=for-the-badge&logo=android&logoColor=white" />
    <img src="https://img.shields.io/badge/ROM-HyperOS%20%7C%20OriginOS%20%7C%20ColorOS-FF6900?style=for-the-badge&logo=android&logoColor=white" />
  </p>

  <p><a href="#-tiếng-việt">🇻🇳 Tiếng Việt</a> • <a href="#-english">🇬🇧 English</a></p>
</div>

---

## 🇻🇳 Tiếng Việt

### 💡 Giới thiệu
**FCM xTer v1.1.26** giữ nguyên triết lý **tinh gọn chuẩn SetEdit**: không yêu cầu root, không kích hoạt khóa *Cài đặt bị hạn chế (Restricted settings)*, không xung đột với ứng dụng Ngân hàng / VNeID. Phiên bản **v1.1.26** nâng cấp lõi thành **Bộ giữ nhịp FCM & Vị trí đa ROM Trung Quốc** (ưu tiên chuyên sâu **Xiaomi/Redmi HyperOS** cùng engine riêng cho **Vivo/iQOO OriginOS**, **OPPO ColorOS** và **Realme UI**), đồng thời sửa triệt để trạng thái tích xanh **"GMS & Vị trí"** trên HyperOS.

### ✨ Tính năng nổi bật (v1.1.26)
* **Sửa tích xanh "GMS & Vị trí" trên Xiaomi / Redmi HyperOS:**
  * Khác với Vivo/iQOO OriginOS (hiển thị Google Location như một ứng dụng rời), **HyperOS** gộp Google Location vào `com.google.android.gms.persistent` và `com.android.location.fused` / `com.xiaomi.location.fused`.
  * Tự động hợp nhất đủ **12 gói lõi** (`gms`, `gms.persistent`, `gms.location`, `gsf`, `location`, `location.fused`, `com.xiaomi.location.fused`, `apps.adm`, `apps.maps`, `vending`, `fcmxter`, `setedit`) vào `MILLET_NO_RESTRICT_APP` + bảng phụ HyperOS (`POWER_SAVE_PRE_CLEAN_WHITE_LIST`) và bật trạng thái xanh **"Đã bảo vệ / Đã nạp GMS + Location Fused vào MILLET"**.
* **Động cơ đa ROM Trung Quốc (`ChineseRomEngine`) + Huy hiệu ROM trực tiếp:**
  1. **Xiaomi / Redmi / POCO (HyperOS / MIUI):** Tự động nạp `MILLET`, cấp đặc quyền Shizuku (`deviceidle whitelist`, `RUN_IN_BACKGROUND allow`, `RUN_ANY_IN_BACKGROUND allow`, `am set-standby-bucket active`) và nút mở nhanh Tự khởi chạy & Pin GMS.
  2. **Vivo / iQOO (OriginOS / FuntouchOS):** Hiển thị rõ không dùng `MILLET` của Xiaomi, kích hoạt Shizuku đa tầng và nút mở nhanh **Mức tiêu thụ pin nền cao (PEM)** & **Tự khởi chạy**.
  3. **OPPO / Realme / OnePlus (ColorOS / Realme UI):** Hiển thị rõ cơ chế đóng băng **Athena / Hans** thay cho `MILLET`, kích hoạt Shizuku và nút mở nhanh **Tự khởi chạy** & **Cho phép chạy nền**.
* **Động cơ đánh thức FCM 3 tầng (Không cần Chế độ máy bay) & Cửa sổ OTA chuẩn Markdown:**
  1. **Tầng 1 — Xung mạng VPN cục bộ (`FcmNetworkPulseVpnService`):** Tạo giao diện TUN `10.255.255.1/32` không route trong **600ms** (không ngắt Wi-Fi/5G) để reset bộ đếm lùi của GMS.
  2. **Tầng 2 — Đánh thức GMS Service & đo `mtalk.google.com:5228`:** Gọi `GcmService`/`McsService`, phát broadcast `GTALK_HEARTBEAT` & `MCS` và đo ping TLS trực tiếp.
  3. **Tầng 3 — Tự động tăng cường qua Shizuku:** Thực thi lệnh đặc quyền theo đúng từng dòng ROM Trung Quốc khi Shizuku được cấp phép.
* **Dịch vụ giữ nhịp `START_STICKY` + SetEdit tích hợp + VietQR.**

### 🚀 Hướng dẫn cài đặt & Sử dụng
1. **Tải & Cài đặt:** Tải `FCM-xTer-v1.1.26.apk` trong mục **Releases** (hoặc cập nhật OTA trực tiếp từ v1.0.2 / v1.0.26 / v1.0.27).
2. **Cấp quyền cơ bản cho FCM xTer:** Bật **Sửa cài đặt hệ thống**, **Không hạn chế pin** và mở nút tắt OEM **Tự khởi chạy / Pin nền** ngay trên Trang chủ hoặc tab Thiết bị.
3. **Đánh thức & Kiểm tra FCM:** Nhấn **Gửi nhịp tim FCM (Wake)** để xác nhận `mtalk.google.com:5228 Reachable` và tích xanh **GMS & Vị trí**.

---

## 🇬🇧 English

### 💡 Overview
**FCM xTer v1.1.26** follows **SetEdit's clean, zero-restriction architecture** (no root required, no sideload Restricted Settings lock, 100% safe for banking/e-ID apps) and upgrades the core into a **Universal Chinese ROM FCM & Location Keep-Alive Suite** with deep optimization for **Xiaomi/Redmi HyperOS** plus dedicated engines for **Vivo/iQOO OriginOS**, **OPPO ColorOS**, and **Realme UI**.

### ✨ Key Features (v1.1.26)
* **Green "GMS & Location" Fix on Xiaomi / Redmi HyperOS:**
  * Explains cleanly in UI why HyperOS bundles Google Location inside `com.google.android.gms.persistent` and `com.android.location.fused` / `com.xiaomi.location.fused` instead of a standalone icon like OriginOS.
  * Automatically injects all **12 core packages** (`gms`, `gms.persistent`, `gms.location`, `gsf`, `location`, `location.fused`, `com.xiaomi.location.fused`, `apps.adm`, `apps.maps`, `vending`, `fcmxter`, `setedit`) into `MILLET_NO_RESTRICT_APP` plus HyperOS secondary whitelists, turning **GMS & Location** green (**Protected**).
* **Universal Chinese ROM Engine & Live ROM Badge:**
  1. **Xiaomi / Redmi / POCO (HyperOS / MIUI):** `MILLET` whitelist sync, privileged Shizuku commands (`deviceidle whitelist`, `RUN_ANY_IN_BACKGROUND allow`, `am set-standby-bucket active`), and 1-tap Autostart / Battery shortcuts.
  2. **Vivo / iQOO (OriginOS / FuntouchOS):** Clear non-MILLET indicator, Shizuku background privilege boosts, and 1-tap deep-links to **High Background Power Consumption (PEM)** & **Autostart**.
  3. **OPPO / Realme / OnePlus (ColorOS / Realme UI):** Clear **Athena / Hans** freezer note, Shizuku hooks, and 1-tap deep-links to **Auto-launch** & **Allow Background Activity**.
* **Zero-Root 3-Stage FCM Reconnect Engine & Markdown OTA Modal:** Preserves the 600ms zero-route local `VpnService` pulse (`FcmNetworkPulseVpnService`), GMS service poke, `mtalk.google.com:5228` TLS latency probe, and high-contrast Markdown OTA dialog.

### 🚀 How to Use
1. **Install APK:** Download `FCM-xTer-v1.1.26.apk` from **Releases** (or update directly via the in-app OTA updater).
2. **Grant Core Permissions & OEM Settings:** Allow **Modify system settings**, **No battery restrictions**, and use the live OEM shortcut buttons on Home or Device.
3. **Wake & Verify FCM:** Tap **Send FCM Heartbeat (Wake)** and confirm `mtalk.google.com:5228 Reachable` and green **GMS & Location** status.

---

### 🙏 Credits & License
- **Core Concept & Architecture Inspiration:** Inspired by **FCM Guard** & **SetEdit**.
* **UI Design & Development:** Created by **xTer**.

<div align="center">
  <br/>
  <b>© 2026 xTer. All rights reserved.</b>
</div>
