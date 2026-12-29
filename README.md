<div align="center">
  <img src="app/src/main/res/mipmap-xxxhdpi/ic_launcher.png" width="110" height="110" alt="xTer Flow Logo" />
  <h1>xTer Flow v1.2.35</h1>
  <p><b>Fix thông báo ROM China • Dịch thuật AI • Thời tiết Shader &amp; Lịch Việt 100% miễn phí</b><br/>
  <i>iOS Liquid Glass • Open-Meteo • 5–7 Octave Volumetric Clouds • Redesigned Live Widgets • Swipe &amp; Wheel Calendar</i></p>

  <p>
    <img src="https://img.shields.io/badge/Version-1.2.35-00C6FF?style=for-the-badge" />
    <img src="https://img.shields.io/badge/License-100%25%20Free-2EA043?style=for-the-badge" />
    <img src="https://img.shields.io/badge/Android-11%20~%2017-3DDC84?style=for-the-badge&logo=android&logoColor=white" />
    <img src="https://img.shields.io/badge/ROM-HyperOS%20%7C%20OriginOS%20%7C%20ColorOS-FF6900?style=for-the-badge&logo=android&logoColor=white" />
  </p>

  <p><a href="#-tiếng-việt">🇻🇳 Tiếng Việt</a> • <a href="#-english-us">🇺🇸 English (US)</a></p>
</div>

---

## 🇻🇳 Tiếng Việt

### 💡 Giới thiệu
**xTer Flow v1.2.35** kết hợp công cụ **Fix thông báo ROM China** chuyên sâu (HyperOS, OriginOS, ColorOS) với **Dịch thuật & Phụ đề AI trên thiết bị**, **Hệ thống Shader Thời tiết 5–7 tầng không nhấp nháy**, **Widget màn hình chính tái thiết kế**, **Thiên văn Pha trăng chân thực** và **Lịch Việt Âm/Dương UTC+7 vuốt ngang + bánh xe chọn ngày** — **100% miễn phí, không Root, Shizuku, ADB hay API key trả phí**.

### ✨ Tính năng nổi bật (v1.2.35)
* **Engine Shader Thời tiết thế hệ mới:** AGSL `RuntimeShader` 5–7 octave domain-warped FBM thích ứng cấu hình, ánh sáng tán xạ, viền bạc, tự đổ bóng, chuyển trạng thái mượt mà không nhấp nháy và hỗ trợ fallback không đa giác cho Android 12 trở xuống.
* **Tái thiết kế toàn bộ Widget màn hình chính:** Bố cục cân đối lấy cảm hứng Apple Weather / Xiaomi Weather cho đủ kích thước (Nhỏ, Gọn, 4×2, 4×3, 4×4, Tuần, Flip Clock), mây trôi 8 khung hình cross-dissolve mượt mà an toàn Binder IPC, cùng tùy chỉnh kích thước/vị trí Mặt Trăng & Mặt Trời.
* **Lịch Việt hiện đại & Bộ chọn ngày bánh xe:** Vuốt ngang mượt mà để chuyển tháng (`HorizontalPager`), giữ nguyên thuật toán Âm lịch UTC+7 chính xác, cùng hộp thoại thêm sự kiện với **bánh xe cuộn 3 cột Ngày / Tháng / Năm**.
* **Bảo toàn toàn bộ tính năng cốt lõi:** Tìm kiếm vị trí toàn cầu & xã/phường VN sau sáp nhập, `SetEdit` trong **Thiết bị**, FCM Keep-Alive, dual flavor (`legacy` & `android14`) và đồng bộ Firestore.

### 🚀 Hướng dẫn sử dụng
1. **Cài đặt:** Tải `xTer-Flow-v1.2.35.apk` (mặc định `targetSdk = 22`) hoặc `xTer-Flow-v1.2.35-android14-compat.apk` (`targetSdk = 24` cho thiết bị Android 14+ / HyperOS 1) từ mục **Releases**.
2. **Đăng nhập & Phê duyệt:** Đăng nhập Google để xác thực thiết bị qua `access_control/{deviceId}`.
3. **Sử dụng:** Mở tab **Thiết bị** để bảo vệ FCM `mtalk.google.com:5228`, mở tab **Tool** để bật thanh dịch nổi / phụ đề AI / dịch camera / dịch hội thoại, và mở **Hồ sơ → Chat với Admin** khi cần hỗ trợ.

---

## 🇺🇸 English (US)

### 💡 Overview
**xTer Flow v1.2.35** combines **Fix China ROM Notifications** (HyperOS, OriginOS, ColorOS) with **on-device AI Translation**, a **zero-flicker 5–7 octave AGSL Weather Engine**, **redesigned Apple/Xiaomi-inspired Live Home Widgets**, **photorealistic Moon & Sun rendering**, and a **swipeable Vietnam UTC+7 Lunar Calendar with scroll-wheel date selection** — **100% free with zero Root, Shizuku, ADB, or paid API keys**.

### ✨ Key Features (v1.2.35)
* **Ultimate Real-Time Weather Shader Engine:** Adaptive 5–7 octave domain-warped FBM AGSL shader with self-shadowing, silver lining, atmospheric scattering, smooth environment transitions, zero flicker, and seamless tileable fallback on older Android versions.
* **Redesigned Home-Screen Widgets & Live Preview:** Re-proportioned layouts for Small, Compact, 4×2, 4×3, 4×4, Week, and Flip Clock with prominent temperatures, 8-frame cross-dissolve cloud motion under safe Binder IPC limits, and customizable Moon/Sun size & position.
* **Modern Vietnamese Calendar & Wheel Picker:** Smooth horizontal swipe month navigation (`HorizontalPager`), preserved UTC+7 lunar accuracy & Vietnamese holidays, and a 3-column scroll-wheel (`Day / Month / Year`) event creator.
* **Preserved Core Experience:** Retains global & post-merger Vietnam geocoding, `SetEdit` inside **Device**, FCM Keep-Alive, dual build flavors (`legacy` & `android14`), and real-time Firestore sync.

### 🚀 Quick Start
1. **Install:** Download `xTer-Flow-v1.2.35.apk` (default `targetSdk = 22`) or `xTer-Flow-v1.2.35-android14-compat.apk` (`targetSdk = 24` for Android 14+ / HyperOS 1 devices) from **Releases**.
2. **Sign in & Verify:** Sign in with Google to verify device status in `access_control/{deviceId}`.
3. **Protect & Translate:** Use **Device** for FCM keep-alive, **Tool** for floating translation / live subtitles / camera / conversation modes, and **Profile → Chat with Admin** for direct support.

---

### 🙏 Credits & License
Built with Kotlin, Jetpack Compose, Material 3, Firebase, Google ML Kit, and CameraX. © 2026 xTer.
