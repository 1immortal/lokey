# Lokey - Android TV Screen Lock & Parental Control

**Lokey** is a secure, user-friendly Screen Lock and Parental Protection application designed specifically for **Android TV** and **Google TV**.

---

## 📺 Highlights & Features

- **Designed for Android TV (10-foot UI)**: Built following official Google TV App Quality Guidelines, with full D-Pad remote control navigation, high-contrast focus indicators, and 5% TV overscan safe padding.
- **Bilingual Interface**: Seamless support for **Hebrew (עברית)** and **English**.
- **Fixed LTR Numeric Keypad**: Crucial requirement met — the numeric PIN keypad (1-9, 0) **always displays Left-to-Right (LTR)** regardless of the device language or RTL layout direction.
- **Physical Remote Support**: Direct input using 0-9 number keys on remotes that have physical numeric buttons, alongside virtual D-pad selection.
- **Google Play Store Policy Compliant**:
  - Transparent **Prominent Disclosure** before requesting any sensitive permissions (Usage Stats / Accessibility / Overlay).
  - Designed for **Parental Controls and TV Privacy** (allowed categories).
  - Explicit anti-lockout protection with master recovery mechanisms.
  - Strictly adheres to Google Play's policy prohibiting anti-uninstallation traps.
- **Comprehensive TV Lock Modes**:
  - Boot / Wake-up Lock: Prompts for PIN when the TV turns on or exits standby/screensaver.
  - App Lock: Protects individual apps (e.g. YouTube, Netflix, Google Play Store, Settings).
  - Inactivity Timeout Lock.

---

## 🛠 Tech Stack & Architecture

- **Language**: Kotlin 2.0+
- **Minimum SDK**: Android 8.0 (API level 26 - Android TV Oreo)
- **Target SDK**: Android 14+ (API level 34+)
- **Architecture**: MVVM with Android Architecture Components (Coroutines, StateFlow, EncryptedSharedPreferences)
- **UI System**: Android TV Leanback-compatible UI with custom DPAD focus animations and state drawables.

---

## 🚀 Building & Running

1. Open the project in **Android Studio** (Giraffe or newer).
2. Connect your Android TV device via ADB:
   ```bash
   adb connect <TV_IP_ADDRESS>:5555
   ```
3. Run the app directly:
   ```bash
   ./gradlew installDebug
   ```

---

## 📜 Google Play Compliance Checklist

- [x] `android.software.leanback` declared with `required="false"`.
- [x] `android.hardware.touchscreen` declared with `required="false"`.
- [x] `CATEGORY_LEANBACK_LAUNCHER` intent filter present for TV home screen integration.
- [x] 320x180 xhdpi TV Banner provided (`android:banner`).
- [x] Fixed landscape orientation (`android:screenOrientation="landscape"`).
- [x] Prominent disclosures displayed prior to sensitive permission requests.
- [x] D-Pad focus indicators visible on all interactive elements.
- [x] Clean uninstall permitted (no device admin trap).
