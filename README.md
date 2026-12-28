<div align="center">
  <img src="app/src/main/res/mipmap-xxxhdpi/ic_launcher.png" width="110" height="110" alt="xTer Flow Logo" />
  <h1>xTer Flow v1.2.33</h1>
  <p><b>Fix thông báo ROM China • Dịch thuật AI • Thời tiết &amp; Lịch Việt Âm/Dương 100% miễn phí</b><br/>
  <i>iOS Liquid Glass • Open-Meteo • Vietnam UTC+7 Lunar Engine • 4-Tab Weather &amp; Calendar • 3-Zone Home Widgets</i></p>

  <p>
    <img src="https://img.shields.io/badge/Version-1.2.33-00C6FF?style=for-the-badge" />
    <img src="https://img.shields.io/badge/License-100%25%20Free-2EA043?style=for-the-badge" />
    <img src="https://img.shields.io/badge/Android-11%20~%2017-3DDC84?style=for-the-badge&logo=android&logoColor=white" />
    <img src="https://img.shields.io/badge/ROM-HyperOS%20%7C%20OriginOS%20%7C%20ColorOS-FF6900?style=for-the-badge&logo=android&logoColor=white" />
  </p>

  <p><a href="#-tiếng-việt">🇻🇳 Tiếng Việt</a> • <a href="#-english-us">🇺🇸 English (US)</a></p>
</div>

---

## 🇻🇳 Tiếng Việt

### 💡 Giới thiệu
**xTer Flow v1.2.33** kết hợp công cụ **Fix thông báo ROM China** chuyên sâu (HyperOS, OriginOS, ColorOS) với **Dịch thuật & Phụ đề AI trên thiết bị**, **Thời tiết Open-Meteo**, **Lịch Việt Âm/Dương UTC+7** và **Widget màn hình chính** — **100% miễn phí, không Root, Shizuku, ADB hay API key trả phí**.

### ✨ Tính năng nổi bật (v1.2.33)
* **Menu Thời tiết 4 tab đồng bộ giao diện Hồ sơ:**
  1. **Widget:** Xem trước trực tiếp 8 kiểu bố cục (`Nhỏ`, `Gọn`, `4×2/4×3/4×4`, `Tuần gọn`, `Tuần + thời tiết`, `Flip Clock`), ghim 1 chạm & 3 vùng chạm độc lập (Giờ → Đồng hồ, Ngày/Âm → Lịch, Thời tiết → Thời tiết chung).
  2. **Giao diện:** 4 preset kính mờ (`Soft Glass`, `Tối giản trong suốt`, `HyperOS`, `Sáng thanh lịch`), tùy chỉnh độ mờ, bo góc, màu chữ, cỡ chữ/độ đậm & căn lề.
  3. **Thời tiết chung:** Open-Meteo API miễn phí (hiện tại, theo giờ, 10 ngày tới, tìm thành phố, GPS, cảnh báo mưa/UV/nhiệt độ cực đoan).
  4. **Lịch & Lịch của tôi:** Lịch tháng Dương/Âm với **chấm đỏ (`#EF4444`) ngày lễ Việt Nam đầy đủ** và **chấm xanh (`#3B82F6`) sự kiện cá nhân**, chi tiết ngày (Can Chi, Tiết khí, tháng đủ/thiếu), chuyển đổi Dương ↔ Âm nhanh, và đếm ngược sự kiện **`Dương lịch` / `Âm lịch`** (tháng nhuận, lặp lại hàng năm, nhắc thông báo).
* **Động cơ Âm lịch Việt Nam (UTC+7):** Thuật toán thiên văn Hồ Ngọc Đức (`LunarConverter.kt`) kèm đối chiếu an toàn `XiaomiLunarReader.kt` & cache ngày.
* **Bảo toàn toàn bộ tính năng v1.2.32:** Popup ngôn ngữ độ tương phản cao, dịch màn hình trực tiếp theo vị trí chữ gốc, kiểm tra Gemini bối cảnh màn hình + cảnh báo sau khởi động lại, dual flavor (`legacy` `targetSdk=22` & `android14` `targetSdk=24`), `DeviceModelMapper.kt` và đồng bộ Firestore.

### 🚀 Hướng dẫn sử dụng
1. **Cài đặt:** Tải `xTer-Flow-v1.2.33.apk` (mặc định `targetSdk = 22`) hoặc `xTer-Flow-v1.2.33-android14-compat.apk` (`targetSdk = 24` cho thiết bị Android 14+ / HyperOS 1) từ mục **Releases**.
2. **Đăng nhập & Phê duyệt:** Đăng nhập Google để xác thực thiết bị qua `access_control/{deviceId}`.
3. **Sử dụng:** Mở tab **Thiết bị** để bảo vệ FCM `mtalk.google.com:5228`, mở tab **Tool** để bật thanh dịch nổi / phụ đề AI / dịch camera / dịch hội thoại, và mở **Hồ sơ → Chat với Admin** khi cần hỗ trợ.

---

## 🇺🇸 English (US)

### 💡 Overview
**xTer Flow v1.2.33** combines **Fix China ROM Notifications** (HyperOS, OriginOS, ColorOS) with **on-device AI Translation**, **free Open-Meteo Weather**, **Vietnam UTC+7 Lunar Calendar**, and **customizable home screen widgets** — **100% free with zero Root, Shizuku, ADB, or paid API keys**.

### ✨ Key Features (v1.2.33)
* **4-Tab Weather & Calendar Hub (synced with Profile UI/UX):**
  1. **Widget:** Live preview across 8 layouts (`Small`, `Compact`, `4×2/4×3/4×4`, `Week`, `Week + Weather`, `Flip Clock`), 1-tap pin & 3 independent click zones (Clock → DeskClock, Date/Lunar → Calendar, Weather → General Weather tab).
  2. **Appearance:** 4 glass presets, opacity/blur/corner sliders, colors, separate Clock/Lunar/Weather fonts & alignment.
  3. **General Weather:** Free Open-Meteo API (current, hourly, 10-day forecast, city search, GPS fallback, rain/UV/temp alerts).
  4. **Calendar & My Events:** Monthly Solar/Lunar grid with **RED (`#EF4444`) Vietnam holiday dots** and **BLUE (`#3B82F6`) personal event dots**, Day Detail card (Can Chi, solar terms, month length), Solar ↔ Lunar converter, and Solar/Lunar countdown manager with yearly repeat and reminders.
* **Vietnam UTC+7 Lunar Engine:** Exact Hồ Ngọc Đức astronomical algorithm (`LunarConverter.kt`) with safe `XiaomiLunarReader.kt` cross-checking and daily caching.
* **Preserved Core Experience:** Retains high-contrast language pickers, Google Lens-style screen translation, Gemini screen context health check + post-reboot alert, dual build flavors (`legacy` & `android14`), `DeviceModelMapper.kt`, and real-time Firestore sync.

### 🚀 Quick Start
1. **Install:** Download `xTer-Flow-v1.2.33.apk` (default `targetSdk = 22`) or `xTer-Flow-v1.2.33-android14-compat.apk` (`targetSdk = 24` for Android 14+ / HyperOS 1 devices) from **Releases**.
2. **Sign in & Verify:** Sign in with Google to verify device status in `access_control/{deviceId}`.
3. **Protect & Translate:** Use **Device** for FCM keep-alive, **Tool** for floating translation / live subtitles / camera / conversation modes, and **Profile → Chat with Admin** for direct support.

---

### 🙏 Credits & License
Built with Kotlin, Jetpack Compose, Material 3, Firebase, Google ML Kit, and CameraX. © 2026 xTer.
