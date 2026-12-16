<div align="center">
  <img src="app/src/main/res/mipmap-xxxhdpi/ic_launcher.png" width="110" height="110" alt="FCM xTer Logo" />
  <h1>FCM xTer v1.1.27</h1>
  <p><b>Bộ giữ nhịp FCM (`mtalk.google.com:5228`) & GPS/Find Hub toàn diện cho ROM Trung Quốc (Xiaomi HyperOS, Vivo/iQOO OriginOS, OPPO ColorOS, Realme UI)</b><br/>
  <i>Universal Chinese ROM FCM & Location Keep-Alive Suite with Single-Source-of-Truth `MILLET_NO_RESTRICT_APP` writer, immediate 5/5 GMS & Location read-back verification, 3-stage Zero-Root FCM Reconnect Engine, and Markdown OTA updater</i></p>

  <p>
    <img src="https://img.shields.io/badge/Version-1.1.27-00C6FF?style=for-the-badge" />
    <img src="https://img.shields.io/badge/License-100%25%20Free-2EA043?style=for-the-badge" />
    <img src="https://img.shields.io/badge/Android-11%20~%2017-3DDC84?style=for-the-badge&logo=android&logoColor=white" />
    <img src="https://img.shields.io/badge/ROM-HyperOS%20%7C%20OriginOS%20%7C%20ColorOS-FF6900?style=for-the-badge&logo=android&logoColor=white" />
  </p>

  <p><a href="#-tiếng-việt">🇻🇳 Tiếng Việt</a> • <a href="#-english">🇬🇧 English</a></p>
</div>

---

## 🇻🇳 Tiếng Việt

### 💡 Giới thiệu
**FCM xTer v1.1.27** giữ nguyên triết lý **tinh gọn chuẩn SetEdit**: không yêu cầu root, không kích hoạt khóa *Cài đặt bị hạn chế (Restricted settings)*, không xung đột với ứng dụng Ngân hàng / VNeID. Phiên bản **v1.1.27** sửa triệt để lỗi `MILLET_NO_RESTRICT_APP` bị mất các gói GMS & Vị trí ẩn khi bật/tắt app người dùng, đồng thời tích hợp cơ chế **đọc lại xác thực 5/5 gói lõi** và **xem trực tiếp chuỗi MILLET** ngay trong ứng dụng.

### ✨ Tính năng nổi bật (v1.1.27)
* **Hàm ghi `MILLET_NO_RESTRICT_APP` hợp nhất duy nhất (`writeMilletWhitelist`):**
  * Mọi đường ghi `Settings.System["MILLET_NO_RESTRICT_APP"]` (khởi động app, bật/tắt từng ứng dụng, nút **"Cập nhật Whitelist ngay"**, `ContentObserver` trong `FcmKeepAliveService` và `ProtectionSyncWorker`) đều đi qua **1 hàm chuẩn duy nhất**.
  * Hợp nhất bằng `LinkedHashSet` (giữ nguyên thứ tự, không trùng lặp): các ứng dụng người dùng đã chọn + mục hợp lệ sẵn có trong hệ thống + **6 gói lõi bắt buộc luôn nằm cuối chuỗi**: `com.xter.fcmxter`, `com.google.android.gms`, `com.google.android.gms.persistent`, `com.google.android.gsf`, `com.google.android.location`, `com.android.location.fused` (không tự ý chèn `io.github.muntashirakon.setedit` nếu người dùng không tự chọn).
* **Xác thực đọc lại tức thì & Xem trực tiếp chuỗi MILLET:**
  * Đọc lại ngay `Settings.System.getString(contentResolver, "MILLET_NO_RESTRICT_APP")` sau khi ghi để kiểm tra từng gói.
  * Huy hiệu **"GMS & Vị trí"** trên Trang chủ chỉ chuyển **XANH ("Đã bảo vệ • Đủ 5/5 gói GMS & Location")** khi tất cả 5/5 gói lõi GMS/Location thực sự tồn tại trong chuỗi đọc lại; chạm vào huy hiệu để xem trực tiếp toàn bộ chuỗi `MILLET_NO_RESTRICT_APP`.
* **Động cơ đa ROM Trung Quốc (`ChineseRomEngine`) + Huy hiệu ROM trực tiếp:**
  1. **Xiaomi / Redmi / POCO (HyperOS / MIUI):** Đồng bộ `MILLET`, Shizuku `deviceidle whitelist`, `RUN_ANY_IN_BACKGROUND allow`, `standby-bucket active` & nút mở nhanh Tự khởi chạy / Pin GMS.
  2. **Vivo / iQOO (OriginOS / FuntouchOS):** Hiển thị rõ không dùng `MILLET`, tăng cường Shizuku & nút mở thẳng **Pin nền cao (PEM)** và **Tự khởi chạy**.
  3. **OPPO / Realme / OnePlus (ColorOS / Realme UI):** Ghi chú cơ chế **Athena / Hans**, Shizuku & nút mở thẳng **Tự khởi chạy** và **Cho phép chạy nền**.
* **Động cơ đánh thức FCM 3 tầng (Không cần Chế độ máy bay) & Cửa sổ OTA chuẩn Markdown.**

### 🚀 Hướng dẫn cài đặt & Sử dụng
1. **Tải & Cài đặt:** Tải `FCM-xTer-v1.1.27.apk` trong mục **Releases** (hoặc cập nhật OTA trực tiếp từ các phiên bản trước).
2. **Cấp quyền cơ bản:** Bật **Sửa cài đặt hệ thống**, **Không hạn chế pin** và mở nút tắt OEM **Tự khởi chạy / Pin nền** trên Trang chủ hoặc tab Thiết bị.
3. **Kiểm tra & Đánh thức FCM:** Nhấn **Gửi nhịp tim FCM (Wake)** để xác nhận `mtalk.google.com:5228 Reachable`, hoặc chạm vào huy hiệu **Đã bảo vệ • Đủ 5/5 gói GMS & Location** để xem trực tiếp chuỗi `MILLET_NO_RESTRICT_APP`.

---

## 🇬🇧 English

### 💡 Overview
**FCM xTer v1.1.27** follows **SetEdit's clean, zero-restriction architecture** (no root required, no sideload Restricted Settings lock, 100% safe for banking/e-ID apps) with a **Universal Chinese ROM FCM & Location Engine** for Xiaomi HyperOS, Vivo/iQOO OriginOS, OPPO ColorOS, and Realme UI. Version **1.1.27** eliminates the bug where toggling user apps stripped hidden GMS & Location packages from `MILLET_NO_RESTRICT_APP`.

### ✨ Key Features (v1.1.27)
* **Single-Source-of-Truth `writeMilletWhitelist` Engine:**
  * Every `Settings.System["MILLET_NO_RESTRICT_APP"]` write (app launch, per-app toggle, "Protect Now", `FcmKeepAliveService` `ContentObserver`, and background workers) routes through one centralized `LinkedHashSet` merger.
  * Preserves checked user apps + existing non-unchecked entries, never force-injects `io.github.muntashirakon.setedit`, and always appends the 6 mandatory packages at the end: `com.xter.fcmxter`, `com.google.android.gms`, `com.google.android.gms.persistent`, `com.google.android.gsf`, `com.google.android.location`, and `com.android.location.fused`.
* **Immediate Read-Back Verification & Live Inspection:**
  * Reads back `Settings.System.getString(contentResolver, "MILLET_NO_RESTRICT_APP")` immediately after writing.
  * The **GMS & Location** status badge turns **GREEN ("Protected • 5/5 GMS & Location")** only when all 5/5 core GMS & Location packages exist in the read-back string, and tapping the badge previews the live `MILLET_NO_RESTRICT_APP` string in-app.
* **Universal Chinese ROM Engine, 3-Stage Zero-Root FCM Reconnect & Markdown OTA Modal:** Preserves OEM-specific HyperOS / OriginOS / ColorOS deep-links, 600ms local `VpnService` pulse (`FcmNetworkPulseVpnService`), GMS service wake, Shizuku hooks, and high-contrast Markdown OTA updates.

### 🚀 How to Use
1. **Install APK:** Download `FCM-xTer-v1.1.27.apk` from **Releases** (or update via the in-app OTA updater).
2. **Grant Core Permissions & OEM Settings:** Allow **Modify system settings**, **No battery restrictions**, and configure OEM **Autostart / Background Power** shortcuts.
3. **Verify & Wake FCM:** Tap **Send FCM Heartbeat (Wake)** and tap the **GMS & Location** badge anytime to inspect the live `MILLET_NO_RESTRICT_APP` string.

---

### 🙏 Credits & License
- **Core Concept & Architecture Inspiration:** Inspired by **FCM Guard** & **SetEdit**.
* **UI Design & Development:** Created by **xTer**.

<div align="center">
  <br/>
  <b>© 2026 xTer. All rights reserved.</b>
</div>
