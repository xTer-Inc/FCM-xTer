<div align="center">
  <img src="app/src/main/res/mipmap-xxxhdpi/ic_launcher.png" width="110" height="110" alt="xTer Flow Logo" />
  <h1>xTer Flow v1.2.34</h1>
  <p><b>Fix thông báo ROM China • Dịch thuật AI • Thời tiết 3D &amp; Thiên văn Pha trăng 100% miễn phí</b><br/>
  <i>iOS Liquid Glass • Open-Meteo • Realistic Moon &amp; Sun • 3D Weather Sky • 8 Widget Themes</i></p>

  <p>
    <img src="https://img.shields.io/badge/Version-1.2.34-00C6FF?style=for-the-badge" />
    <img src="https://img.shields.io/badge/License-100%25%20Free-2EA043?style=for-the-badge" />
    <img src="https://img.shields.io/badge/Android-11%20~%2017-3DDC84?style=for-the-badge&logo=android&logoColor=white" />
    <img src="https://img.shields.io/badge/ROM-HyperOS%20%7C%20OriginOS%20%7C%20ColorOS-FF6900?style=for-the-badge&logo=android&logoColor=white" />
  </p>

  <p><a href="#-tiếng-việt">🇻🇳 Tiếng Việt</a> • <a href="#-english-us">🇺🇸 English (US)</a></p>
</div>

---

## 🇻🇳 Tiếng Việt

### 💡 Giới thiệu
**xTer Flow v1.2.34** kết hợp công cụ **Fix thông báo ROM China** chuyên sâu (HyperOS, OriginOS, ColorOS) với **Dịch thuật & Phụ đề AI trên thiết bị**, **Thời tiết Open-Meteo 3D**, **Thiên văn Pha trăng chân thực**, **Lịch Việt Âm/Dương UTC+7** và **Widget màn hình chính** — **100% miễn phí, không Root, Shizuku, ADB hay API key trả phí**.

### ✨ Tính năng nổi bật (v1.2.34)
* **Mặt Trăng & Mặt Trời chân thực (`RealisticCelestialRenderer.kt`):** Bề mặt Mặt trăng chi tiết (biển bazan, hố va chạm, bóng 3D chuẩn từng pha & earthshine) dùng chung cho cả UI và Widget; hiển thị quầng Mặt trời & đĩa che khi có **Nhật thực**.
* **Cập nhật `Thiên văn & Pha trăng` trực tiếp:** Cung đường Mặt trời ban ngày và **Cung đường Mặt trăng** ban đêm (`Trăng mọc` – `Trăng lặn`), thẻ trạng thái góc cao độ & nhắc lịch thiên thực Việt Nam 2026–2030.
* **Hiệu ứng Thời tiết 3D cấp độ Xiaomi Weather:** Mây khối thể tích đa tầng, chữ số nhiệt độ glass 3D che một phần Mặt trời, mưa/tuyết/sương mù bay trước chữ, và **thanh biên độ nhiệt độ gradient** trong dự báo 10 ngày.
* **8 giao diện Widget đồng bộ thời tiết trực tiếp:** Bổ sung `Bầu trời động (Theo thời tiết)`, `Đêm Thiên văn (Cosmic Dark)`, `Hoàng hôn Gradient`, `Cyber Neon` với icon vector sắc nét, bitmap Mặt trăng chân thực & 3 vùng chạm độc lập.
* **Bảo toàn toàn bộ tính năng v1.2.33:** Tìm kiếm vị trí toàn cầu & xã/phường VN sau sáp nhập, `SetEdit` trong **Thiết bị**, Lịch Âm UTC+7 + `Lịch của tôi`, dual flavor (`legacy` & `android14`), và đồng bộ Firestore.

### 🚀 Hướng dẫn sử dụng
1. **Cài đặt:** Tải `xTer-Flow-v1.2.34.apk` (mặc định `targetSdk = 22`) hoặc `xTer-Flow-v1.2.34-android14-compat.apk` (`targetSdk = 24` cho thiết bị Android 14+ / HyperOS 1) từ mục **Releases**.
2. **Đăng nhập & Phê duyệt:** Đăng nhập Google để xác thực thiết bị qua `access_control/{deviceId}`.
3. **Sử dụng:** Mở tab **Thiết bị** để bảo vệ FCM `mtalk.google.com:5228`, mở tab **Tool** để bật thanh dịch nổi / phụ đề AI / dịch camera / dịch hội thoại, và mở **Hồ sơ → Chat với Admin** khi cần hỗ trợ.

---

## 🇺🇸 English (US)

### 💡 Overview
**xTer Flow v1.2.34** combines **Fix China ROM Notifications** (HyperOS, OriginOS, ColorOS) with **on-device AI Translation**, **free 3D Open-Meteo Weather**, **photorealistic Moon & Sun rendering**, **Vietnam UTC+7 Lunar Calendar**, and **8 live-synced home widget themes** — **100% free with zero Root, Shizuku, ADB, or paid API keys**.

### ✨ Key Features (v1.2.34)
* **Photorealistic Moon & Sun Rendering (`RealisticCelestialRenderer.kt`):** Procedural lunar maria, craters, spherical terminator shading & earthshine shared across in-app UI and RemoteViews widgets, plus dynamic Sun corona & Solar Eclipse disc rendering.
* **Upgraded Live `Thiên văn & Pha trăng` Arc:** Switches seamlessly between the golden Daytime Sun Arc and silver-blue **Nighttime Moon Arc** (`Moonrise` – `Moonset`) with live elevation status and 2026–2030 Vietnam eclipse alerts.
* **Xiaomi-Style 3D Weather Sky & Forecast Bars:** Volumetric multi-layer clouds, sleek glass temperature numerals with Sun occlusion depth, foreground rain/snow/mist layers, and gradient temperature range bars across the 10-day forecast.
* **8 Widget Themes with Live Sync:** Adds `Dynamic Weather Sky`, `Cosmic Dark`, `Sunset Gradient`, and `Cyber Neon` presets with crisp vector weather drawables, realistic Moon bitmaps, and 3 independent click zones.
* **Preserved Core Experience:** Retains global & post-merger Vietnam geocoding, `SetEdit` inside **Device**, UTC+7 Lunar Calendar + My Events, dual build flavors (`legacy` & `android14`), and real-time Firestore sync.

### 🚀 Quick Start
1. **Install:** Download `xTer-Flow-v1.2.34.apk` (default `targetSdk = 22`) or `xTer-Flow-v1.2.34-android14-compat.apk` (`targetSdk = 24` for Android 14+ / HyperOS 1 devices) from **Releases**.
2. **Sign in & Verify:** Sign in with Google to verify device status in `access_control/{deviceId}`.
3. **Protect & Translate:** Use **Device** for FCM keep-alive, **Tool** for floating translation / live subtitles / camera / conversation modes, and **Profile → Chat with Admin** for direct support.

---

### 🙏 Credits & License
Built with Kotlin, Jetpack Compose, Material 3, Firebase, Google ML Kit, and CameraX. © 2026 xTer.
