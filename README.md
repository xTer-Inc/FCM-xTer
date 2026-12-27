<div align="center">
  <img src="app/src/main/res/mipmap-xxxhdpi/ic_launcher.png" width="110" height="110" alt="xTer Flow Logo" />
  <h1>xTer Flow v1.2.32</h1>
  <p><b>Fix thông báo ROM China • Dịch thuật &amp; Phụ đề AI offline 100% miễn phí</b><br/>
  <i>iOS Liquid Glass • On-device ML Kit Translation • Live Subtitles • Admin Chat &amp; Approval Gate • 5/5 GMS Keep-Alive</i></p>

  <p>
    <img src="https://img.shields.io/badge/Version-1.2.32-00C6FF?style=for-the-badge" />
    <img src="https://img.shields.io/badge/License-100%25%20Free-2EA043?style=for-the-badge" />
    <img src="https://img.shields.io/badge/Android-11%20~%2017-3DDC84?style=for-the-badge&logo=android&logoColor=white" />
    <img src="https://img.shields.io/badge/ROM-HyperOS%20%7C%20OriginOS%20%7C%20ColorOS-FF6900?style=for-the-badge&logo=android&logoColor=white" />
  </p>

  <p><a href="#-tiếng-việt">🇻🇳 Tiếng Việt</a> • <a href="#-english-us">🇺🇸 English (US)</a></p>
</div>

---

## 🇻🇳 Tiếng Việt

### 💡 Giới thiệu
**xTer Flow v1.2.32** kết hợp công cụ **Fix thông báo ROM China** chuyên sâu (Xiaomi/Redmi HyperOS, Vivo/iQOO OriginOS, OPPO/OnePlus/Realme ColorOS) với **Thanh dịch nổi & Phụ đề AI trực tiếp 100% miễn phí trên thiết bị** (Google ML Kit OCR, nhận diện ngôn ngữ tự động, dịch offline, SpeechRecognizer & CameraX) — **không cần Root, Shizuku, ADB hay API key trả phí**.

### ✨ Tính năng nổi bật (v1.2.32)
* **Tab Tool & Dịch thuật AI miễn phí trên thiết bị:** Thanh dịch nổi gọn nhẹ, **Phụ đề AI**, **Dịch màn hình trực tiếp theo vị trí chữ gốc**, **Dịch camera (CameraX + ML Kit OCR)**, **Dịch hội thoại 2 chiều**, chọn ngôn ngữ đích độ tương phản cao mặc định Tiếng Việt, và ô **Quick Settings "Dịch phụ đề xTer"**.
* **Gemini & Bối cảnh màn hình:** Trình kiểm tra trạng thái chỉ đọc (`Settings.Secure`), cảnh báo đẩy sau khi khởi động lại nếu trợ lý bị reset về `None`, hướng dẫn từng bước và nút mở nhanh cài đặt Voice Input / Ứng dụng trợ lý số mặc định.
* **Tách riêng Thông báo & Chat với Admin:** Mục **Thông báo của tôi** ở chế độ chỉ đọc; chuyển khung nhắn tin thời gian thực vào **Hồ sơ → Chat với Admin**.
* **Thực thi khóa thiết bị nghiêm ngặt (`access_control/{deviceId}`):** Khi bị khóa/xóa/chờ duyệt lại, ứng dụng lập tức dừng mọi dịch vụ nền, thanh dịch nổi, phụ đề trực tiếp và khóa các ô Quick Settings (`STATE_UNAVAILABLE`).
* **Bảo toàn toàn bộ tính năng cốt lõi:** Giữ nguyên giao diện **iOS Liquid Glass**, hộp thoại/popup độ mờ cao dễ đọc, dual flavor (`legacy` `targetSdk=22` và `android14` `targetSdk=24`), `MILLET_NO_RESTRICT_APP` cho Xiaomi, `DeviceModelMapper.kt` và đồng bộ Firestore.

### 🚀 Hướng dẫn sử dụng
1. **Cài đặt:** Tải `xTer-Flow-v1.2.32.apk` (mặc định `targetSdk = 22`) hoặc `xTer-Flow-v1.2.32-android14-compat.apk` (`targetSdk = 24` cho thiết bị Android 14+ / HyperOS 1) từ mục **Releases**.
2. **Đăng nhập & Phê duyệt:** Đăng nhập Google để xác thực thiết bị qua `access_control/{deviceId}`.
3. **Sử dụng:** Mở tab **Thiết bị** để bảo vệ FCM `mtalk.google.com:5228`, mở tab **Tool** để bật thanh dịch nổi / phụ đề AI / dịch camera / dịch hội thoại, và mở **Hồ sơ → Chat với Admin** khi cần hỗ trợ.

---

## 🇺🇸 English (US)

### 💡 Overview
**xTer Flow v1.2.32** combines a dedicated **Fix China ROM Notifications** suite (Xiaomi/Redmi HyperOS, Vivo/iQOO OriginOS, OPPO/OnePlus/Realme ColorOS) with a **100% free on-device Translation & Live Subtitles bar** powered by Google ML Kit, Android `SpeechRecognizer`, `MediaProjection`, and CameraX — **zero Root, Shizuku, ADB, or paid API keys required**.

### ✨ Key Features (v1.2.32)
* **Center Tool Tab & Free On-Device Translation:** Floating translation bar, **Live Subtitles**, **In-Place Screen Translate**, **Camera Translate**, **2-way Conversation Translate**, high-contrast Auto-Detect → Vietnamese target language picker, and the **"Dịch phụ đề xTer"** Quick Settings tile.
* **Gemini & Screen Context Health Check:** Read-only `Settings.Secure` status scanner with a post-reboot notification alert if the system resets the assistant from Google to None, plus a step-by-step setup guide and shortcut.
* **Split Notifications & Dedicated Admin Chat:** Read-only **My Messages** notification view paired with a full-screen **Chat with Admin** page under **Profile**.
* **Strict Ban / Delete Enforcement (`access_control/{deviceId}`):** Immediately halts all foreground services, floating bars, live subtitles, jobs, and disables Quick Settings tiles (`STATE_UNAVAILABLE`) when a device is banned, deleted, or awaiting re-approval.
* **Preserved Core Experience:** Retains **iOS Liquid Glass** styling, high-opacity readable modals, dual build flavors (`legacy` & `android14`), Xiaomi `MILLET_NO_RESTRICT_APP`, `DeviceModelMapper.kt`, and real-time Firestore sync.

### 🚀 Quick Start
1. **Install:** Download `xTer-Flow-v1.2.32.apk` (default `targetSdk = 22`) or `xTer-Flow-v1.2.32-android14-compat.apk` (`targetSdk = 24` for Android 14+ / HyperOS 1 devices) from **Releases**.
2. **Sign in & Verify:** Sign in with Google to verify device status in `access_control/{deviceId}`.
3. **Protect & Translate:** Use **Device** for FCM keep-alive, **Tool** for floating translation / live subtitles / camera / conversation modes, and **Profile → Chat with Admin** for direct support.

---

### 🙏 Credits & License
Built with Kotlin, Jetpack Compose, Material 3, Firebase, Google ML Kit, and CameraX. © 2026 xTer.
