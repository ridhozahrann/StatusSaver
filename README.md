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
      <img src="https://img.shields.io/badge/Release-v1.2.0-success?style=flat-square" alt="Latest Release" />
    </a>
    <img src="https://img.shields.io/badge/License-MIT-blue?style=flat-square" alt="MIT License" />
  </p>
</div>

---

## Overview

**Status Saver** (`com.statussaver.app`) is built natively with Kotlin and Jetpack Compose following modern Android Scoped Storage best practices. Designed with a strict **zero-bloatware** philosophy, it contains no ads, no analytics, no backend dependencies, and requires no internet permission—delivering smooth 60fps browsing and instant gallery exports in an R8-minified APK under 2 MB.

---

## Download & Quick Start

1. Download the signed release APK (`StatusSaver-v1.2.0.apk`) from the [GitHub Releases](https://github.com/ridhozahrann/StatusSaver/releases/latest) page.
2. Install the APK on your Android device (Android 7.0 / API 24 or newer).
3. View any photo or video status inside **WhatsApp** or **WA Business** first so the media is cached on your device.
4. Open **Status Saver**, tap **Grant Folder Access**, and confirm **"Use this folder"** on the pre-selected `.Statuses` directory.
5. Navigate across **Status**, **Saved**, **Tools**, and **Settings** using the bottom navigation bar; swipe between **Photos** and **Videos**, long-press to batch-save or delete, or tap any item for full-screen preview.

---

## Key Features

- **4-Tab Material 3 Bottom Navigation:** Switch effortlessly between **Status** (Photos & Videos), **Saved**, **Tools** (Direct Chat), and **Settings**.
- **Dual-Source Switching:** Seamlessly toggle between **WhatsApp** (`com.whatsapp`) and **WA Business** (`com.whatsapp.w4b`) statuses from a single segmented control, with validated `.Statuses` folder selection.
- **Saved Gallery Filter & Sort:** Filter saved media by **All**, **Photos**, or **Videos** and sort by **Newest**, **Oldest**, or **Largest size**, including in-app deletion from `StatusSaver`.
- **Direct Chat Tool:** Start WhatsApp or WA Business chats (with optional pre-filled message and local recent number history) without saving phone numbers to your contacts.
- **Customizable Grid & Player Settings:** Choose **Auto**, **2**, **3**, or **4** grid columns, toggle **Mute videos by default** for fullscreen previews, and manage WhatsApp/WA Business folder permissions.
- **Multi-Select & Batch Actions:** Long-press any thumbnail to select multiple items, select all, and batch-save to Gallery or batch-delete from Saved.
- **Scoped Storage Compliant (Android 11–15):** Uses Android's **Storage Access Framework (SAF)** with `EXTRA_INITIAL_URI` targeting `.Statuses`, persists read permissions (`takePersistableUriPermission`), and auto-refreshes on resume.
- **Immediate Gallery Indexing:**
  - **Android 10+ (API 29+):** Writes directly via `MediaStore` (`IS_PENDING` atomic commit) into `Pictures/StatusSaver` and `Movies/StatusSaver`.
  - **Android 7–9 (API 24–28):** Saves to public storage directories and invokes `MediaScannerConnection.scanFile()` so items appear immediately in Google Photos and system galleries.
- **Material 3 (Material You) & Localization:** Supports **Dynamic Color** on Android 12+, an **Emerald / Teal** fallback on Android 7–11, Light & Dark themes, predictive back, and **English + Indonesian** localization.
- **60fps Grid & Full-Screen Viewer:** Coil disk-cached thumbnails (`coil-compose` + `coil-video`), lazy video duration loading, pinch-to-zoom & double-tap image viewer, lightweight native `VideoView` playback (seekbar, mute/unmute, lifecycle pause), media details bottom sheet, and native Share integration.

---

## Tech Stack & Project Structure

| Component | Technology |
| :--- | :--- |
| Language | Kotlin (`2.0.21`) |
| UI & Theme | Jetpack Compose (BOM `2024.10.01`), Material 3 (`material3`), Extended Icons |
| Async & State | Kotlin Coroutines (`Dispatchers.IO`), `StateFlow` / buffered `SharedFlow`, `AndroidViewModel` |
| Storage Access | Storage Access Framework (`DocumentsContract`, `DocumentFile`) |
| Gallery Export | `MediaStore` API (API 29+) & `MediaScannerConnection` (API 24–28) |
| Media Rendering | Coil (`coil-compose`, `coil-video` + DiskCache), Android `VideoView` |
| Optimization | R8 Code & Resource Shrinking, Lossy/Q92 WebP Adaptive Icons |

```text
app/src/main/java/com/statussaver/app/
├── MainActivity.kt               # Edge-to-edge host, SAF/storage launchers, ON_RESUME refresh
├── StatusSaverApp.kt             # Application class & Coil ImageLoaderFactory (DiskCache + VideoFrameDecoder)
├── data/
│   ├── AppPreferences.kt         # Grid column, default mute & Direct Chat history preferences
│   ├── StatusItem.kt             # WhatsAppSource enum & @Immutable StatusItem model
│   └── StatusRepository.kt       # SAF queries, MediaStore Saved queries/deletes, duration cache
├── ui/
│   ├── StatusStateLogic.kt       # Pure selection, Saved filter/sort & phone normalization helpers
│   ├── StatusViewModel.kt        # Unidirectional state, source cache, batch actions & buffered events
│   ├── PermissionScreen.kt       # Reusable SAF folder permission card & source selector
│   ├── StatusGridScreen.kt       # 4-tab NavigationBar shell, Status/Saved grids & Quick Save
│   ├── ToolsScreen.kt            # Direct Chat form & local recent phone numbers
│   ├── SettingsScreen.kt         # Grid columns, default mute toggle & folder access management
│   ├── PreviewScreen.kt          # Full-screen pager, pinch/double-tap zoom, VideoView, Media Details sheet
│   └── theme/
│       └── Theme.kt              # Material 3 Dynamic Color & Emerald fallback theme
└── utils/
    └── StorageHelper.kt          # SAF initial URI & validation, file filters, gallery & share intents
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
4. Run unit tests, lint, and build the APK:
   ```bash
   ./gradlew testDebugUnitTest lint assembleDebug assembleRelease
   ```
   The minified release APK will be generated at `app/build/outputs/apk/release/app-release.apk`.

---

## License, Privacy & Disclaimer

- **License:** Distributed under the [MIT License](LICENSE).
- **100% Offline:** Status Saver does not request `INTERNET` permission, collect telemetry, or upload any media off your device.
- **Disclaimer:** This project is an independent utility and is not affiliated with, endorsed by, or sponsored by WhatsApp LLC or Meta Platforms, Inc. Please respect media owners' copyright and privacy before saving or sharing statuses.
