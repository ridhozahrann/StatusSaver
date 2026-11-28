<div align="center">
  <img src="assets/logo.png" width="128" alt="Status Saver Logo" />
  <h1>Status Saver</h1>
  <p>Aplikasi Android native yang ringan (&lt; 5 MB), cepat, dan bebas <em>bloatware</em> untuk melihat serta menyimpan status WhatsApp (WhatsApp Reguler &amp; WA Business) berupa foto dan video langsung ke galeri perangkat.</p>
</div>

## Fitur Utama

- **Dual Source Selector:** Beralih cepat antara status **WhatsApp** dan **WA Business**.
- **Scoped Storage Compliant (Android 11–15):** Menggunakan **Storage Access Framework (SAF)** dengan izin persisten sehingga folder `.Statuses` cukup dipilih satu kali.
- **Immediate Gallery Indexing:** Foto disimpan ke `Pictures/StatusSaver` dan video ke `Movies/StatusSaver` menggunakan `MediaStore` (`IS_PENDING`) untuk Android 10+, serta `MediaScannerConnection` untuk Android 7–9 agar langsung muncul di Galeri / Google Photos.
- **Material 3 (Material You):** Mendukung *Dynamic Color* pada Android 12+ dan palet *Emerald / Teal* untuk Android 7–11, lengkap dengan *Light & Dark Mode*.
- **Preview & Quick Save:** Grid thumbnail 60fps menggunakan Coil (`VideoFrameDecoder`), *pull-to-refresh*, tombol simpan cepat (*Quick Save*), *zoom* foto, *video player* layar penuh dengan *seekbar* & *mute*, serta fitur *Share*.

## Tech Stack

- **Bahasa:** Kotlin
- **UI:** Jetpack Compose + Material 3 (`material3`, `material-icons-extended`)
- **Storage & Media:** Android SAF (`DocumentFile`, `DocumentsContract`), `MediaStore API`, `VideoView`
- **Image/Video Thumbnail:** Coil (`coil-compose`, `coil-video`)
- **Min SDK:** 24 (Android 7.0) | **Target / Compile SDK:** 35 (Android 15)

## Unduh APK

APK rilis yang sudah ditandatangani tersedia di halaman [GitHub Releases](https://github.com/ridhozahrann/StatusSaver/releases).

## Cara Build Lokal

1. Pastikan JDK 17/21 dan Android SDK (API 35) sudah terpasang.
2. Buat file `local.properties` di root proyek:
   ```properties
   sdk.dir=/path/to/Android/Sdk
   ```
3. *(Opsional)* Untuk menandatangani build rilis dengan keystore sendiri, buat `keystore.properties` di root proyek:
   ```properties
   storeFile=keystore/release.jks
   storePassword=your_store_password
   keyAlias=statussaver
   keyPassword=your_key_password
   ```
4. Jalankan unit test dan build APK:
   ```bash
   ./gradlew testDebugUnitTest assembleRelease
   ```
   Output APK berada di `app/build/outputs/apk/release/app-release.apk`.
