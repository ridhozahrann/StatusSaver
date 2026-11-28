<div align="center">
  <img src="assets/logo.png" width="128" alt="Status Saver Logo" />
  <h1>Status Saver</h1>
  <p>
    A lightweight (&lt; 2 MB), fast, and privacy-first native Android application for viewing and saving WhatsApp and WhatsApp Business statuses directly to your device gallery.
  </p>

  <p>
    <img src="https://img.shields.io/badge/Platform-Android%207.0%2B%20(API%2024--35)-006C51?style=flat-square&logo=android&logoColor=white" alt="Android API 24-35" />
    <img src="https://img.shields.io/badge/Kotlin-2.0.21-7F52FF?style=flat-square&logo=kotlin&logoColor=white" alt="Kotlin" />
    <img src="https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?style=flat-square&logo=jetpackcompose&logoColor=white" alt="Jetpack Compose Material 3" />
    <a href="https://github.com/ridhozahrann/StatusSaver/releases/latest">
      <img src="https://img.shields.io/badge/Release-v1.0.0-success?style=flat-square" alt="Latest Release" />
    </a>
    <img src="https://img.shields.io/badge/APK%20Size-~1.8%20MB-006C51?style=flat-square" alt="APK Size" />
  </p>
</div>

---

## Overview

**Status Saver** (`com.statussaver.app`) is built natively with Kotlin and Jetpack Compose following modern Android Scoped Storage best practices. Designed with a strict **zero-bloatware** philosophy, it contains no ads, no analytics, no backend dependencies, and requires no internet permission—delivering smooth 60fps browsing and instant gallery exports in an R8-minified APK under 2 MB.

---

## Download & Quick Start

1. Download the signed release APK (`StatusSaver-v1.0.0.apk`) from the [GitHub Releases](https://github.com/ridhozahrann/StatusSaver/releases/latest) page.
2. Install the APK on your Android device (Android 7.0 / API 24 or newer).
3. View any photo or video status inside **WhatsApp** or **WA Business** first so the media is cached on your device.
4. Open **Status Saver**, tap **Izinkan Akses Folder** (Grant Folder Access), and confirm **"Use this folder"** on the pre-selected `.Statuses` directory.
5. Browse statuses across the **Photo** and **Video** tabs, preview full-screen, or tap Quick Save to export directly to your gallery.

---

## Key Features

- **Dual-Source Switching:** Seamlessly toggle between **WhatsApp** (`com.whatsapp`) and **WA Business** (`com.whatsapp.w4b`) statuses from a single segmented control.
- **Scoped Storage Compliant (Android 11–15):** Uses Android's **Storage Access Framework (SAF)** with `EXTRA_INITIAL_URI` targeting `.Statuses` and persists read permissions (`takePersistableUriPermission`) so access is granted only once.
- **Immediate Gallery Indexing:**
  - **Android 10+ (API 29+):** Writes directly via `MediaStore` (`IS_PENDING` atomic commit) into `Pictures/StatusSaver` and `Movies/StatusSaver`.
  - **Android 7–9 (API 24–28):** Saves to public storage directories and invokes `MediaScannerConnection.scanFile()` so items appear immediately in Google Photos and system galleries.
- **Material 3 (Material You) Design:** Supports **Dynamic Color** on Android 12+ with a custom **Emerald / Teal** palette fallback on Android 7–11, complete with Light and Dark themes.
- **60fps Grid & Full-Screen Viewer:**
  - Thumbnail loading and first-frame video decoding powered by Coil (`coil-compose` + `coil-video`), automatically filtering out `.nomedia` and hidden files.
  - Pull-to-refresh, file count badges, video duration pills, and one-tap Quick Save indicators.
  - Full-screen `HorizontalPager` preview with pinch/double-tap image zoom, lightweight native `VideoView` playback (seekbar, mute/unmute, lifecycle-aware pause), and native Share sheet integration.

---

## Tech Stack & Project Structure

| Component | Technology |
| :--- | :--- |
| Language | Kotlin (`2.0.21`) |
| UI & Theme | Jetpack Compose (BOM `2024.10.01`), Material 3 (`material3`), Extended Icons |
| Async & State | Kotlin Coroutines (`Dispatchers.IO`), `StateFlow` / `SharedFlow`, `AndroidViewModel` |
| Storage Access | Storage Access Framework (`DocumentsContract`, `DocumentFile`) |
| Gallery Export | `MediaStore` API (API 29+) & `MediaScannerConnection` (API 24–28) |
| Media Rendering | Coil (`coil-compose`, `coil-video`), Android `VideoView` |
| Optimization | R8 Code Shrinking & Resource Shrinking (`isMinifyEnabled = true`) |

```text
app/src/main/java/com/statussaver/app/
├── MainActivity.kt               # Edge-to-edge host, SAF & storage permission launchers, navigation
├── StatusSaverApp.kt             # Application class & Coil ImageLoaderFactory (VideoFrameDecoder)
├── data/
│   ├── StatusItem.kt             # WhatsAppSource enum & StatusItem model
│   └── StatusRepository.kt       # SAF directory queries, duration cache, MediaStore & legacy export
├── ui/
│   ├── StatusViewModel.kt        # Unidirectional UI state & Snackbar event management
│   ├── PermissionScreen.kt       # Onboarding & SAF folder permission guide
│   ├── StatusGridScreen.kt       # Source switcher, Photo/Video tabs, pull-to-refresh grid, Quick Save
│   ├── PreviewScreen.kt          # Full-screen swipe pager, zoomable images & VideoView player
│   └── theme/
│       └── Theme.kt              # Material 3 Dynamic Color & Emerald fallback theme
└── utils/
    └── StorageHelper.kt          # SAF initial URI builder, file filters, gallery & share intents
```

---

## Building from Source

### Prerequisites

- **JDK:** 17 or 21
- **Android SDK:** Compile SDK 35 (Android 15), Build Tools `35.0.1`

### Local Setup

1. Clone the repository:
   ```bash
   git clone https://github.com/ridhozahrann/StatusSaver.git
   cd StatusSaver
   ```
2. Create a `local.properties` file in the project root pointing to your Android SDK:
   ```properties
   sdk.dir=/path/to/Android/Sdk
   ```
3. *(Optional)* To sign release builds with your own keystore, create `keystore.properties` in the project root (falls back to debug signing if omitted):
   ```properties
   storeFile=keystore/release.jks
   storePassword=your_store_password
   keyAlias=statussaver
   keyPassword=your_key_password
   ```
4. Run unit tests and build the APK:
   ```bash
   ./gradlew testDebugUnitTest assembleDebug assembleRelease
   ```
   The minified release APK will be generated at `app/build/outputs/apk/release/app-release.apk`.

---

## Privacy & Disclaimer

- **100% Offline:** Status Saver does not request `INTERNET` permission, collect telemetry, or upload any media off your device.
- **Disclaimer:** This project is an independent utility and is not affiliated with, endorsed by, or sponsored by WhatsApp LLC or Meta Platforms, Inc. Please respect media owners' copyright and privacy before saving or sharing statuses.
