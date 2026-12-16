<div align="center">
  <img src="app/src/main/res/mipmap-xxxhdpi/ic_launcher.png" width="110" height="110" alt="FCM xTer Logo" />
  <h1>FCM xTer v1.2.11</h1>
  <p><b>100% Zero-Shizuku, Zero-ADB, Zero-Helper-App — Bộ giữ nhịp FCM (`mtalk.google.com:5228`) & GPS/Find Hub toàn diện cho ROM Trung Quốc (Xiaomi HyperOS, Vivo/iQOO OriginOS, OPPO ColorOS, Realme UI)</b><br/>
  <i>First-launch unified HyperOS Security permission sheet, 1-Tap Grant Full Permissions, true Zero-Shizuku 5/5 `MILLET_NO_RESTRICT_APP` writer & auto-heal, 3-stage FCM Reconnect Engine, and Markdown OTA updater</i></p>

  <p>
    <img src="https://img.shields.io/badge/Version-1.2.11-00C6FF?style=for-the-badge" />
    <img src="https://img.shields.io/badge/License-100%25%20Free-2EA043?style=for-the-badge" />
    <img src="https://img.shields.io/badge/Android-11%20~%2017-3DDC84?style=for-the-badge&logo=android&logoColor=white" />
    <img src="https://img.shields.io/badge/ROM-HyperOS%20%7C%20OriginOS%20%7C%20ColorOS-FF6900?style=for-the-badge&logo=android&logoColor=white" />
  </p>

  <p><a href="#-tiếng-việt">🇻🇳 Tiếng Việt</a> • <a href="#-english">🇬🇧 English</a></p>
</div>

---

## 🇻🇳 Tiếng Việt

### 💡 Giới thiệu
**FCM xTer v1.2.11** hoàn thiện mô hình **100% Zero-Shizuku, Zero-ADB, không cần ứng dụng phụ trợ**: chỉ cần quyền hệ thống tiêu chuẩn (`WRITE_SETTINGS`) được cấp trực tiếp qua bảng quyền gộp **Bảo mật HyperOS** ngay lần mở đầu tiên, ứng dụng tự động ghi, xác thực và tự phục hồi trọn vẹn **5/5 gói lõi GMS & Vị trí** trong `MILLET_NO_RESTRICT_APP`.

### ✨ Tính năng nổi bật (v1.2.11)
* **Bảng quyền gộp HyperOS tự động lần đầu & nút "Cấp Full Quyền (1 Chạm)":**
  * Lần mở đầu tiên tự động xin nhóm quyền runtime (`GET_INSTALLED_APPS`, `POST_NOTIFICATIONS`, `READ_MEDIA_*` / `READ_EXTERNAL_STORAGE`), sau đó mở thẳng **`PermissionsEditorActivity`** (`miui.intent.action.APP_PERM_EDITOR`) để bạn bật tất cả công tắc và bấm **OK** một lần duy nhất.
  * Ngay khi quay lại ứng dụng (`onResume`), `writeMilletWhitelist` tự chạy tức thì đưa **GMS & Vị trí** lên **5/5** màu xanh mà không cần thao tác thêm.
  * Tab Thiết bị tích hợp nút **"Cấp Full Quyền (1 Chạm)"** mở lại bảng quyền gộp bất kỳ lúc nào.
* **Hàm ghi duy nhất `writeMilletWhitelist` — Zero-Shizuku, không khoảng trắng & Tự phục hồi:**
  * Mọi đường ghi (`onCreate`, `onResume`, bật/tắt từng app, **"Cập nhật Whitelist ngay"**, `ContentObserver` & worker) hợp nhất `LinkedHashSet` theo chuẩn `pkg1,pkg2,pkg3` (không khoảng trắng sau dấu phẩy) và luôn giữ 6 gói lõi ở cuối chuỗi: `com.xter.fcmxter`, `com.google.android.gms`, `com.google.android.gms.persistent`, `com.google.android.gsf`, `com.google.android.location`, `com.android.location.fused`.
  * Tạm ngưng `ContentObserver` trong khi ghi để tránh xung đột, ghi song song `Settings.System.putString` + `ContentValues`, đọc lại kiểm tra **5/5** và tự động khôi phục nếu HyperOS xóa mất whitelist khi gỡ ứng dụng khác.
  * Nút **"Cập nhật Whitelist ngay"** ghi thẳng và thông báo **`Đã cập nhật Whitelist thành công (5/5 gói GMS & Vị trí)!`** khi `WRITE_SETTINGS` đã cấp.
* **Động cơ đa ROM Trung Quốc (HyperOS, OriginOS, ColorOS / Realme UI), Động cơ đánh thức FCM 3 tầng (VPN pulse 600ms) & Cửa sổ OTA chuẩn Markdown.**

### 🚀 Hướng dẫn cài đặt & Sử dụng
1. **Tải & Cài đặt:** Tải `FCM-xTer-v1.2.11.apk` trong mục **Releases** (hoặc cập nhật OTA trực tiếp).
2. **Bật quyền 1 lần:** Cấp quyền ở lần mở đầu hoặc chạm **"Cấp Full Quyền (1 Chạm)"** trong tab Thiết bị -> gạt bật các quyền và bấm **OK**.
3. **Kiểm tra & Đánh thức FCM:** Quay về Trang chủ xác nhận **Đã bảo vệ • Đủ 5/5 gói GMS & Location** (chạm vào huy hiệu để xem chuỗi `MILLET_NO_RESTRICT_APP` trực tiếp) và nhấn **Gửi nhịp tim FCM (Wake)**.

---

## 🇬🇧 English

### 💡 Overview
**FCM xTer v1.2.11** achieves a **100% Zero-Shizuku, Zero-ADB, Zero-Helper-App** workflow: standard `WRITE_SETTINGS` granted through the unified **HyperOS Security** permission sheet lets the app directly write, verify, and auto-heal all **5/5 core GMS & Location packages** inside `MILLET_NO_RESTRICT_APP`.

### ✨ Key Features (v1.2.11)
* **First-Launch Unified HyperOS Permission Sheet & "Grant Full Permissions (1-Tap)":**
  * Requests the runtime permission batch (`GET_INSTALLED_APPS`, `POST_NOTIFICATIONS`, `READ_MEDIA_*` / `READ_EXTERNAL_STORAGE`), then automatically opens Xiaomi Security's **`PermissionsEditorActivity`** (`miui.intent.action.APP_PERM_EDITOR`).
  * As soon as you tap **OK** and return (`onResume`), `writeMilletWhitelist` automatically writes and jumps **GMS & Location** straight to **5/5** GREEN.
  * Includes **"Grant Full Permissions (1-Tap)"** in the Device tab to reopen the unified permission sheet anytime.
* **Zero-Shizuku `5/5` `MILLET_NO_RESTRICT_APP` Writer & Auto-Heal:**
  * Centralizes every write through `writeMilletWhitelist` (`LinkedHashSet` union, strict `pkg1,pkg2,pkg3` with no spaces after commas, 6 mandatory packages pinned at the end: `com.xter.fcmxter,com.google.android.gms,com.google.android.gms.persistent,com.google.android.gsf,com.google.android.location,com.android.location.fused`).
  * Pauses `ContentObserver` self-triggers during writes, writes via `Settings.System.putString` + `ContentValues`, reads back to verify **5/5**, and auto-restores silently in `onResume` or `ContentObserver` if HyperOS clears the key.
* **Universal Chinese ROM Engine, 3-Stage FCM Reconnect Engine & Markdown OTA Modal:** Preserves HyperOS / OriginOS / ColorOS / Realme UI shortcuts, 600ms local `VpnService` pulse (`FcmNetworkPulseVpnService`), and high-contrast Markdown OTA updates.

### 🚀 How to Use
1. **Install APK:** Download `FCM-xTer-v1.2.11.apk` from **Releases** (or update via the in-app OTA updater).
2. **Grant Unified Permissions Once:** Toggle permissions in the first-launch HyperOS Security sheet (or tap **"Grant Full Permissions (1-Tap)"** in Device).
3. **Verify & Wake FCM:** Return to Home to see **Protected • 5/5 GMS & Location**, tap the badge to preview live `MILLET_NO_RESTRICT_APP`, and tap **Send FCM Heartbeat (Wake)**.

---

### 🙏 Credits & License
- **Core Concept & Architecture Inspiration:** Inspired by **FCM Guard** & **SetEdit**.
* **UI Design & Development:** Created by **xTer**.

<div align="center">
  <br/>
  <b>© 2026 xTer. All rights reserved.</b>
</div>
