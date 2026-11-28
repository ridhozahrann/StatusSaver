# Product Requirements Document (PRD)

**Target Sistem:** AI Coding Agent (Android Native Development)  
**Nama Aplikasi:** Status Saver  
**Package Name:** `com.statussaver.app`  
**Platform:** Android (Min SDK 24 / Android 7.0 – Target SDK 35 / Android 15)  
**Tech Stack:** Kotlin, Jetpack Compose, Material 3 (`material3`), Storage Access Framework (SAF), MediaStore API, Coil (`coil-compose` & `coil-video`).

---

## 1. Tujuan Produk
Membangun aplikasi Android **Status Saver** yang **sangat ringan (ukuran APK < 5 MB), cepat, tanpa backend/login, dan sepenuhnya berfungsi** untuk melihat serta menyimpan status WhatsApp (WA Reguler & WA Business) berupa **foto** dan **video** langsung ke galeri perangkat.

### Prinsip Utama untuk AI Agent:
* **Zero Bloatware:** Dilarang menggunakan library berat seperti FFmpeg, Firebase, atau framework multi-platform. Gunakan API bawaan Android (`DocumentFile`, `MediaStore`, `ContentResolver`) dan Coil.
* **Scoped Storage Compliant:** Wajib mengikuti aturan privasi Android 11+ (API 30+) menggunakan **Storage Access Framework (SAF)**.
* **Immediate Gallery Indexing:** Media tersimpan harus langsung muncul di aplikasi Galeri / Google Photos tanpa perlu restart perangkat.
* **No Placeholders:** Tulis kode lengkap dan siap kompilasi tanpa komentar `// TODO` atau potongan kode kosong.

---

## 2. Alur Pengguna (User Flow)

1. **Onboarding / Izin Folder (`PermissionScreen`):**
   * Mengecek apakah URI folder `.Statuses` sudah tersimpan di `SharedPreferences` dan masih memiliki izin persisten (`persistedUriPermissions`).
   * Jika belum ada izin, tampilkan layar panduan singkat dengan tombol **Izinkan Akses Folder**.
   * Memicu `Intent.ACTION_OPEN_DOCUMENT_TREE` dengan `DocumentsContract.EXTRA_INITIAL_URI` mengarah langsung ke folder `.Statuses` WhatsApp (mendukung pemilihan folder WA Reguler maupun WA Business).
   * Memanggil `contentResolver.takePersistableUriPermission()` dan menyimpan URI ke `SharedPreferences`.

2. **Halaman Utama (`StatusGridScreen`):**
   * Top bar menampilkan judul **Status Saver** dan pemilih sumber (**WhatsApp** / **WA Business**).
   * Tab utama: **Foto** (`.jpg`, `.jpeg`, `.png`, `.webp`) dan **Video** (`.mp4`), lengkap dengan badge jumlah file.
   * Grid thumbnail media (2 atau 3 kolom) yang diurutkan dari yang terbaru (`lastModified`), dilengkapi fitur *pull-to-refresh* dan tombol simpan cepat (*Quick Save*) di tiap kartu.

3. **Preview & Simpan (`PreviewScreen`):**
   * Mengetuk thumbnail membuka tampilan layar penuh (**Image Viewer** untuk foto, **Video Player** ringan menggunakan `VideoView` atau `Media3 ExoPlayer` untuk video).
   * Menekan tombol **Simpan ke Galeri** menyalin file ke galeri, mengubah status tombol menjadi *Tersimpan*, dan menampilkan notifikasi konfirmasi (*Snackbar*) dengan tombol aksi **Buka Galeri**.

---

## 3. Spesifikasi Teknis

### A. Akses Direktori & Storage Access Framework (SAF)
* **Target Path WhatsApp Reguler:**  
  `primary:Android/media/com.whatsapp/WhatsApp/Media/.Statuses`  
  *(Fallback Android 10 ke bawah: `WhatsApp/Media/.Statuses`)*
* **Target Path WhatsApp Business:**  
  `primary:Android/media/com.whatsapp.w4b/WhatsApp Business/Media/.Statuses`
* **Implementasi SAF:**
  * Gunakan `ActivityResultContracts.OpenDocumentTree` dan `DocumentFile.fromTreeUri()`.
  * Abaikan file tersembunyi sistem seperti `.nomedia` dan file non-media.
  * Jalankan seluruh pembacaan `DocumentFile.listFiles()` dan penyalinan stream (`InputStream` -> `OutputStream`) di `Dispatchers.IO` menggunakan Kotlin Coroutines agar UI tetap 60fps tanpa *lag* atau ANR.

### B. Penyimpanan ke Galeri (`MediaStore API`)
* **Untuk Android 10+ (API 29+):**
  * Insert ke `MediaStore.Images.Media.EXTERNAL_CONTENT_URI` (untuk foto) atau `MediaStore.Video.Media.EXTERNAL_CONTENT_URI` (untuk video).
  * Set `MediaStore.MediaColumns.DISPLAY_NAME` (nama file asli).
  * Set `MediaStore.MediaColumns.MIME_TYPE` (`image/jpeg` atau `video/mp4`).
  * Set `MediaStore.MediaColumns.RELATIVE_PATH` ke `Environment.DIRECTORY_PICTURES + "/StatusSaver"` (foto) atau `Environment.DIRECTORY_MOVIES + "/StatusSaver"` (video).
  * Gunakan `IS_PENDING = 1` saat menulis stream data, lalu ubah ke `IS_PENDING = 0` setelah selesai agar sistem langsung mengindeks media ke galeri.
* **Untuk Android 7–9 (API 24–28):**
  * Tangani izin runtime `WRITE_EXTERNAL_STORAGE`.
  * Simpan ke direktori publik `Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES)/StatusSaver` (atau `DIRECTORY_MOVIES`).
  * Panggil `MediaScannerConnection.scanFile()` agar media langsung muncul di galeri.

---

## 4. Spesifikasi Desain Material 3 (Material You)

* **Dynamic Color & Fallback Theme:**
  * Gunakan `dynamicLightColorScheme` dan `dynamicDarkColorScheme` pada Android 12+ (API 31+).
  * Sediakan palet *fallback* bertema **Emerald / Teal Modern** untuk Android 7–11 (`#006C51` primary light, `#6CDBB5` primary dark).
* **Komponen Material 3:**
  * `TopAppBar` / `CenterAlignedTopAppBar` dengan judul **Status Saver** dan `SingleChoiceSegmentedButtonRow` (atau `FilterChip`) untuk beralih cepat antara sumber **WhatsApp** dan **WA Business**.
  * `PrimaryTabRow` dengan indikator kapsul untuk tab **Foto** dan **Video**.
  * Grid kartu media menggunakan `ElevatedCard` / `Card` dengan sudut membulat (`RoundedCornerShape(16.dp)`), tombol simpan menggunakan `FilledTonalIconButton`, dan badge/indikator durasi untuk item video.
  * Layar izin menggunakan `OutlinedCard` dengan ilustrasi ikon vektor dan tombol aksi utama `Button` (Filled).
  * Gunakan ikon `Icons.Rounded.*` dari `androidx.compose.material:material-icons-extended` serta `SnackbarHost` untuk umpan balik saat status disimpan.
  * Gunakan **Coil** (`AsyncImage` + `VideoFrameDecoder`) untuk merender thumbnail foto dan frame pertama video secara ringan dan hemat memori.

---

## 5. Struktur Proyek yang Disarankan

```text
app/src/main/java/com/statussaver/app/
├── MainActivity.kt               # Entry point, pengecekan izin SAF, navigasi
├── data/
│   ├── StatusItem.kt             # Data class (uri, name, isVideo, lastModified, isSaved)
│   └── StatusRepository.kt       # Logika SAF, pembacaan DocumentFile, & simpan MediaStore
├── ui/
│   ├── theme/
│   │   └── Theme.kt              # Konfigurasi Material 3 Dynamic Color & Fallback Emerald
│   ├── PermissionScreen.kt       # Layar instruksi & tombol trigger SAF
│   ├── StatusGridScreen.kt       # Tab Foto/Video, Grid thumbnail, tombol Quick Save
│   └── PreviewScreen.kt          # Fullscreen Image & Video Player + tombol Save/Share
└── utils/
    └── StorageHelper.kt          # Helper URI initial path & pengecekan status tersimpan
```

---

## 6. Kriteria Penerimaan (Acceptance Criteria)

1. **Build Success:** Proyek dapat dikompilasi dan dijalankan di Android Studio tanpa error dependensi atau API yang *deprecated* secara fatal.
2. **Akses Folder Lancar:** Alur izin SAF berjalan lancar untuk WhatsApp Reguler & WA Business, serta tidak menanyakan izin berulang setelah diberikan.
3. **Deteksi Status Akurat:** Semua status foto dan video tampil di tab masing-masing, sementara file `.nomedia` terfilter dan tidak ikut tampil.
4. **Tampil di Galeri:** Status yang disimpan langsung muncul di aplikasi Google Photos / Galeri bawaan HP dalam folder `StatusSaver` kurang dari 1 detik.
5. **Ringan & Responsif:** Mendukung *Light & Dark Mode* serta *Dynamic Color* Material 3, dan berjalan mulus tanpa *lag* saat *scrolling* atau menyalin file.