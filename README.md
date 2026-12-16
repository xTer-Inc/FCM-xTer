<div align="center">
  <img src="app/src/main/res/mipmap-xxxhdpi/ic_launcher.png" width="110" height="110" alt="FCM xTer Logo" />
  <h1>FCM xTer v1.0.2</h1>
  <p><b>Fix thông báo Google Play Services (`mtalk.google.com:5228`), GPS/Find My Device liên tục, Dịch vụ giữ nhịp bền bỉ & Cập nhật OTA cho Xiaomi (MIUI / HyperOS)</b><br/>
  <i>Multi-vector Google Play Services FCM wake, continuous GPS/Find Hub keep-alive, centered Liquid Glass GitHub OTA updater & built-in SetEdit</i></p>

  <p>
    <img src="https://img.shields.io/badge/Version-1.0.2-00C6FF?style=for-the-badge" />
    <img src="https://img.shields.io/badge/License-100%25%20Free-2EA043?style=for-the-badge" />
    <img src="https://img.shields.io/badge/Android-11%20~%2017-3DDC84?style=for-the-badge&logo=android&logoColor=white" />
    <img src="https://img.shields.io/badge/ROM-HyperOS%20%2F%20MIUI%20China-FF6900?style=for-the-badge&logo=xiaomi&logoColor=white" />
  </p>

  <p><a href="#-tiếng-việt">🇻🇳 Tiếng Việt</a> • <a href="#-english">🇬🇧 English</a></p>
</div>

---

## 🇻🇳 Tiếng Việt

### 💡 Giới thiệu
**FCM xTer v1.0.2** được thiết kế theo triết lý **tinh gọn chuẩn SetEdit**: không yêu cầu ADB/Shizuku, không kích hoạt khóa *Cài đặt bị hạn chế (Restricted settings)* khi cài file APK ngoài, không xung đột với ứng dụng Ngân hàng / VNeID và tối ưu cho Xiaomi MIUI / HyperOS. Ứng dụng tự động ép bộ gói lõi Google Play Services + Vị trí vào **`MILLET_NO_RESTRICT_APP`**, đánh thức kênh push **`mtalk.google.com:5228`** bằng TLS probe thời gian thực, tích hợp sẵn **SetEdit** và cửa sổ **cập nhật OTA Liquid Glass** ngay trong app.

### ✨ Tính năng nổi bật (v1.0.2)
* **Ép whitelist lõi GMS & Vị trí mạnh mẽ (`MILLET_NO_RESTRICT_APP`):** Tự động hợp nhất và ghi đầy đủ `com.google.android.gms`, `com.google.android.gms.persistent`, `com.google.android.gsf`, `com.google.android.location`, `com.android.location.fused`, `com.google.android.apps.adm`, `com.google.android.apps.maps`, `com.android.vending`, `com.xter.fcmxter` và `io.github.muntashirakon.setedit`.
* **Đánh thức FCM đa tầng & đo ping `mtalk.google.com:5228` trực tiếp:** Gửi broadcast tới GMS + GSF (`GTALK_HEARTBEAT` / `MCS_MCS_CONNECTION_SERVICE`), làm mới `ConnectivityManager` và mở kết nối thử TLS tới `mtalk.google.com:5228` để hiển thị độ trễ `Reachable` ngay trên giao diện.
* **Dịch vụ giữ nhịp liên tục bền bỉ (`START_STICKY` + `specialUse`):** Lưu bền vững qua `SharedPreferences`, tự xin quyền thông báo Android 13+, tự phục hồi khi vuốt khỏi Đa nhiệm và gửi nhịp tim FCM định kỳ mỗi 4 phút.
* **Thanh điều hướng Liquid Glass trượt kiểu Apple & Hộp thoại OTA chính giữa màn hình:** Hỗ trợ nhấn giữ vuốt ngang chuyển tab có rung nhẹ, đồng thời tự động kiểm tra bản mới từ GitHub Releases với cửa sổ Liquid Glass chính giữa (`Tải xuống` / `Hủy` -> `Cập nhật ngay`), tự dọn APK cũ trong bộ nhớ đệm trước khi tải.
* **Tích hợp sẵn SetEdit & Hỗ trợ VietQR trực tiếp:** Sửa trực tiếp bảng **`System`**, **`Global`**, **`Secure`**, hỗ trợ 8 ngôn ngữ và chia sẻ mã QR tới ngân hàng / ví điện tử.

### 🚀 Hướng dẫn cài đặt & Sử dụng
1. **Tải & Cài đặt:** Vào mục **Releases** bên cột phải để tải file `FCM-xTer-v1.0.2.apk` và cài lên điện thoại. Các bản sau có thể cập nhật trực tiếp qua hộp thoại OTA hoặc tab **Thiết bị -> Kiểm tra cập nhật**.
2. **Cấp quyền cơ bản cho FCM xTer:** Mở app -> bật **Sửa cài đặt hệ thống (Modify system settings)**, **Không hạn chế pin** và **Tự khởi chạy**.
3. **Kiểm tra FCM & Quản lý ứng dụng:** Nhấn **Mở Chẩn đoán FCM (mtalk.google.com)** hoặc **Gửi nhịp tim FCM (Wake)** để kiểm tra độ trễ `mtalk.google.com:5228`, tick chọn các gói `com.*` muốn giữ chạy nền, hoặc mở tab **SetEdit** để chỉnh sửa khóa hệ thống.

---

## 🇬🇧 English

### 💡 Overview
**FCM xTer v1.0.2** follows **SetEdit's clean, non-restricted permission architecture**: zero ADB/Shizuku overhead, no Android sideload "Restricted settings" lock, and 100% safe for Banking/e-ID apps. It force-syncs **Google Play Services (FCM)** and **continuous GPS / Find My Device** packages into **`MILLET_NO_RESTRICT_APP`**, probes **`mtalk.google.com:5228`** live over TLS, keeps a sticky `specialUse` heartbeat service alive across Recents swipes, and embeds both **SetEdit** and a centered **Liquid Glass GitHub OTA updater**.

### ✨ Key Features (v1.0.2)
* **Mandatory GMS & Location Whitelist Injection:** Automatically merges and writes `gms`, `gms.persistent`, `gsf`, `location`, `location.fused`, `apps.adm`, `apps.maps`, `vending`, `fcmxter`, and `setedit` into `Settings.System` `MILLET_NO_RESTRICT_APP`.
* **Multi-Vector FCM Wake & Live `mtalk.google.com:5228` TLS Probe:** Dispatches explicit GMS + GSF heartbeats, primes `ConnectivityManager`, and probes `mtalk.google.com:5228` to report live reachability latency in the UI.
* **Sticky Keep-Alive Foreground Service (`specialUse`):** Persists switch state in `SharedPreferences`, requests `POST_NOTIFICATIONS` on Android 13+, schedules `onTaskRemoved` restarts, and fires 4-minute FCM heartbeats.
* **Apple-Style Slideable Liquid Glass Navigation & Centered OTA Modal:** Vertical icon+label tabs with horizontal press-and-slide switching, plus a centered Liquid Glass OTA modal (`Download` / `Cancel` -> `Install Now`), cleaning old cached `.apk` files automatically.
* **8-Language Auto-Localization & Direct QR Sharing:** Automatically adapts across 8 languages and shares QR codes directly to payment apps.

### 🚀 How to Use
1. **Install APK:** Download `FCM-xTer-v1.0.2.apk` from **Releases** (future updates can be installed directly via the OTA modal or **Device -> Check for Updates**).
2. **Grant Core Permissions:** Enable **Modify system settings**, **No battery restrictions**, and **Autostart** for FCM xTer.
3. **Verify FCM & Edit System Settings:** Tap **Open FCM Diagnostics (mtalk.google.com)** or **Send FCM Heartbeat** to verify `mtalk.google.com:5228 Reachable`, toggle `com.*` apps, or use the **SetEdit** tab.

---

### 🙏 Credits & License
- **Core Concept & Architecture Inspiration:** Inspired by **FCM Guard** & **SetEdit**.
* **UI Design & Development:** Created by **xTer**.

<div align="center">
  <br/>
  <b>© 2026 xTer. All rights reserved.</b>
</div>
