<div align="center">
  <img src="app/src/main/res/mipmap-xxxhdpi/ic_launcher.png" width="110" height="110" alt="FCM xTer Logo" />
  <h1>FCM xTer v1.0.27</h1>
  <p><b>Động cơ đánh thức & kết nối lại FCM 3 tầng (Không cần bật tắt Chế độ máy bay), giữ nhịp `mtalk.google.com:5228` & GPS/Find Hub cho Xiaomi (MIUI / HyperOS)</b><br/>
  <i>Zero-root 3-stage FCM Reconnect Engine (600ms local loopback VPN pulse + GMS Service bind + Shizuku boost), Markdown OTA updater & continuous GPS/Find Hub keep-alive</i></p>

  <p>
    <img src="https://img.shields.io/badge/Version-1.0.27-00C6FF?style=for-the-badge" />
    <img src="https://img.shields.io/badge/License-100%25%20Free-2EA043?style=for-the-badge" />
    <img src="https://img.shields.io/badge/Android-11%20~%2017-3DDC84?style=for-the-badge&logo=android&logoColor=white" />
    <img src="https://img.shields.io/badge/ROM-HyperOS%20%2F%20MIUI%20China-FF6900?style=for-the-badge&logo=xiaomi&logoColor=white" />
  </p>

  <p><a href="#-tiếng-việt">🇻🇳 Tiếng Việt</a> • <a href="#-english">🇬🇧 English</a></p>
</div>

---

## 🇻🇳 Tiếng Việt

### 💡 Giới thiệu
**FCM xTer v1.0.27** được thiết kế theo triết lý **tinh gọn chuẩn SetEdit**: không yêu cầu root, không kích hoạt khóa *Cài đặt bị hạn chế (Restricted settings)* khi cài file APK ngoài, không xung đột với ứng dụng Ngân hàng / VNeID và tối ưu chuyên sâu cho Xiaomi MIUI / HyperOS. Phiên bản **v1.0.27** nâng cấp hộp thoại **cập nhật OTA Liquid Glass** với trình phân tích Markdown chuẩn đẹp, độ tương phản cao trên cả Nền sáng và Nền tối, kết hợp **Động cơ đánh thức & kết nối lại FCM 3 tầng không cần Chế độ máy bay**.

### ✨ Tính năng nổi bật (v1.0.27)
* **Hộp thoại cập nhật OTA chuẩn Markdown & độ tương phản cao:** Tự động định dạng tiêu đề, danh sách gạch đầu dòng / đánh số, chữ in đậm / in nghiêng và mã `code` sạch sẽ không còn ký tự thô, hiển thị chữ rõ nét trên cả Light/Dark mode và nút **"Cập nhật ngay"** đầy đủ.
* **Động cơ đánh thức FCM 3 tầng (Không cần Chế độ máy bay):**
  1. **Tầng 1 — Xung mạng VPN cục bộ (`FcmNetworkPulseVpnService`):** Tạo giao diện loopback TUN `10.255.255.1/32` không thêm route trong **600ms** rồi đóng ngay (Wi-Fi / 5G không hề bị ngắt), ép `ConnectivityManager` phát sự kiện thay đổi mạng thật để reset bộ đếm lùi `Reconnect Scheduler Alarm` của GMS.
  2. **Tầng 2 — Đánh thức trực tiếp GMS Service & Whitelist:** Tự động ghi trọn bộ 10 gói lõi (`gms`, `gms.persistent`, `gsf`, `location`, `location.fused`, `apps.adm`, `apps.maps`, `vending`, `fcmxter`, `setedit`) vào `MILLET_NO_RESTRICT_APP`, gọi `startService` / `bindService` tới `GcmService` / `McsService` kèm broadcast `GTALK_HEARTBEAT` & `MCS` và đo ping TLS trực tiếp tới `mtalk.google.com:5228`.
  3. **Tầng 3 — Tự động nhận diện Shizuku:** Khi Shizuku đang chạy và đã cấp quyền, tự động thực thi `am broadcast` và `cmd deviceidle whitelist +com.google.android.gms` ở mức hệ thống trên HyperOS chưa mở khóa bootloader.
* **Phản hồi từng bước trực tiếp trên màn hình chính:** Hiển thị tiến trình thời gian thực (`Đang xung mạng đánh thức GMS -> Đã reset lịch kết nối -> mtalk.google.com:5228 Reachable`).
* **Dịch vụ giữ nhịp liên tục bền bỉ (`START_STICKY` + `specialUse`):** Lưu bền vững qua `SharedPreferences`, tự xin quyền thông báo Android 13+, tự phục hồi khi vuốt khỏi Đa nhiệm, gửi nhịp tim FCM mỗi 4 phút và tự xung mạng phục hồi khi `mtalk.google.com:5228` mất phản hồi.
* **Tích hợp sẵn SetEdit & Hỗ trợ VietQR trực tiếp:** Sửa trực tiếp bảng **`System`**, **`Global`**, **`Secure`**, hỗ trợ 8 ngôn ngữ và chia sẻ mã QR tới ngân hàng / ví điện tử.

### 🚀 Hướng dẫn cài đặt & Sử dụng
1. **Tải & Cài đặt:** Vào mục **Releases** bên cột phải để tải file `FCM-xTer-v1.0.27.apk` và cài lên điện thoại (hoặc cập nhật OTA trực tiếp từ các bản trước).
2. **Cấp quyền cơ bản cho FCM xTer:** Mở app -> bật **Sửa cài đặt hệ thống (Modify system settings)**, **Không hạn chế pin** và **Tự khởi chạy**.
3. **Đánh thức & Kiểm tra FCM:** Nhấn **Gửi nhịp tim FCM (Wake)** ngay trên Trang chủ (cấp quyền VPN cục bộ 1 lần duy nhất nếu được hỏi) để chạy trọn bộ xung mạng đánh thức GMS và xác nhận `mtalk.google.com:5228 Reachable`.

---

## 🇬🇧 English

### 💡 Overview
**FCM xTer v1.0.27** follows **SetEdit's clean, non-restricted permission architecture**: zero root required, zero Android sideload "Restricted settings" lock, and 100% safe for Banking/e-ID apps. Version **1.0.27** polishes the centered **GitHub OTA Update Modal** with a complete `AnnotatedString` Markdown release-notes parser, crisp Light/Dark contrast, non-truncating action buttons, and the **3-Stage Airplane-Mode-Free FCM Reconnect Engine**.

### ✨ Key Features (v1.0.27)
* **Full Markdown OTA Modal & High-Contrast Light/Dark UI:** Cleanly parses `###` headings, `-`/`*` bullets, numbered items, `**bold**`, `*italic*`, and inline `` `code` `` spans inside a high-contrast scrollable dialog with crisp non-truncating buttons.
* **Zero-Root 3-Stage FCM Reconnect Engine:**
  1. **Stage 1 — 600ms Local Loopback `VpnService` Pulse (`FcmNetworkPulseVpnService`):** Opens a zero-route TUN interface (`10.255.255.1/32`) for 600ms without disrupting active Wi-Fi/5G traffic, triggering a genuine `ConnectivityManager` network event that resets GMS's stalled reconnect backoff timer.
  2. **Stage 2 — Direct GMS Service Wake & 10-Package Whitelist:** Syncs `gms`, `gms.persistent`, `gsf`, `location`, `location.fused`, `apps.adm`, `apps.maps`, `vending`, `fcmxter`, and `setedit` into `MILLET_NO_RESTRICT_APP`, pokes `GcmService`/`McsService`, dispatches explicit GMS+GSF broadcasts, and measures live `mtalk.google.com:5228` TLS latency.
  3. **Stage 3 — Auto-Detected Shizuku Privileged Wake:** When Shizuku is active and granted, runs `am broadcast --user 0 -a com.google.android.intent.action.GTALK_HEARTBEAT` and `cmd deviceidle whitelist +com.google.android.gms`.
* **Live Step-by-Step Home Feedback:** Streams real-time reconnect stages right inside the Home diagnostics card.
* **Sticky Keep-Alive Foreground Service (`specialUse`):** Persists switch state in `SharedPreferences`, requests `POST_NOTIFICATIONS` on Android 13+, schedules `onTaskRemoved` restarts, and fires 4-minute heartbeats with cooldown-guarded auto-recovery pulses.

### 🚀 How to Use
1. **Install APK:** Download `FCM-xTer-v1.0.27.apk` from **Releases** (or update directly via the in-app OTA modal).
2. **Grant Core Permissions:** Enable **Modify system settings**, **No battery restrictions**, and **Autostart** for FCM xTer.
3. **Wake & Verify FCM:** Tap **Send FCM Heartbeat (Wake)** on Home (approve the one-time local VPN prompt) and verify `mtalk.google.com:5228 Reachable`.

---

### 🙏 Credits & License
- **Core Concept & Architecture Inspiration:** Inspired by **FCM Guard** & **SetEdit**.
* **UI Design & Development:** Created by **xTer**.

<div align="center">
  <br/>
  <b>© 2026 xTer. All rights reserved.</b>
</div>
