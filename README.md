<p align="center">
  <img src="docs/assets/qpulse-logo.png" alt="QPulse Music Logo" width="140" />
</p>

<h1 align="center">QPulse Music</h1>

<p align="center">
  <strong>Pemutar Musik Offline Android Berkecepatan Tinggi Berbasis Rust Core Engine + Jetpack Compose Material 3</strong>
</p>

<p align="center">
  Dibuat &amp; Ditandatangani Secara Digital oleh <strong>Muhammad Qhiran (Qhiran11)</strong> &lt;muhammadqhiran@gmail.com&gt;
</p>

---

## Ringkasan Proyek

**QPulse Music** adalah aplikasi pemutar musik offline Android yang menggabungkan keandalan kecepatan **Rust** untuk komputasi berat (pemindaian penyimpanan lokal paralel, ekstraksi tag & artwork, database SQLite FTS5, manajemen antrian deterministik, dan decoding waveform audio Symphonia) dengan antarmuka **Android Native Jetpack Compose Material 3** bertema AMOLED Dark + Dynamic Color dari album art serta integrasi **AndroidX Media3 `MediaSessionService`** untuk pemutaran latar belakang, notifikasi lockscreen, dan kontrol Bluetooth.

---

## Fitur Utama

### 1. Rust Core Engine (`rust-core/`) — Kecepatan & Keandalan
- **Parallel Local Storage Scanner (`walkdir` + `rayon` + `lofty`)**: Memindai ribuan file audio (`MP3`, `FLAC`, `M4A`, `AAC`, `OGG`, `OPUS`, `WAV`, `WMA`, `ALAC`, `AIFF`, `WV`) secara paralel lintas core CPU.
- **Incremental Diff Scanning**: Menyimpan fingerprint `(file_size, modified_at)` sehingga pemindaian ulang melewatkan file yang tidak berubah dan otomatis membersihkan file yang telah dihapus.
- **Content-Deduplicated Album Art Cache**: Ekstraksi cover embedded dengan hashing FNV-1a 64-bit agar lagu-lagu dalam satu album berbagi satu file cache cover tanpa duplikasi disk.
- **Embedded SQLite + WAL + FTS5 (`rusqlite`)**: Database relasional terstruktur dengan migrasi berversi, mode Write-Ahead Logging (WAL), indeks komposit, dan pencarian teks penuh **FTS5** dalam hitungan mikrodetik.
- **Symphonia Pure-Rust Waveform Analyzer**: Mendekode sinyal audio lokal menjadi envelope RMS waveform interaktif untuk seekbar layar Now Playing beserta telemetri codec, sample rate, dan durasi decode.
- **Deterministic Playback Queue State Machine**: Shuffle Fisher-Yates yang dapat dibalik ke urutan asli, Repeat (`Off`, `All`, `One`), *Play Next*, *Add to Queue*, reorder antrian, dan persistensi antrian + posisi terakhir ke SQLite.
- **Panic-Safe JNI Bridge**: Seluruh panggilan JNI dibungkus `std::panic::catch_unwind` dengan amplop JSON terstruktur `CoreResponse<T>`.

### 2. Android Native UI & Audio (`android-app/`)
- **Tampilan Autentik Pemutar Musik Modern**: Tema AMOLED Dark `#080A10` (opsional Pure Black `#000000`) + **Dynamic Color Palette** yang bertransisi halus mengikuti warna cover album lagu aktif.
- **Navigasi 4 Bagian**:
  - **Beranda**: Sapaan dinamis, Quick Actions (*Putar Acak*, *Favorit*, *Pindai Musik*, *Antrian*), carousel *Baru Diputar*, *Sering Diputar*, *Baru Ditambahkan*, dan kartu telemetri Rust Engine.
  - **Pustaka**: Tab **Lagu** (dengan opsi urutkan A–Z, Artis, Album, Terbaru, Durasi, Sering Diputar), **Album** (grid 2 kolom), **Artis**, dan **Folder** penyimpanan lokal.
  - **Playlist & Favorit**: Kartu hero **Favorit**, Smart Playlists (*Baru Diputar*, *Sering Diputar*), dan **Playlist Kustom** (buat, ubah nama, hapus, tambah/keluarkan lagu, simpan antrian jadi playlist).
  - **Pengaturan & Tentang**: Pemindaian ulang & benchmark kecepatan Rust, **Equalizer 5-Band** (6 preset hardware AudioEffect), **Sleep Timer**, **Kecepatan Pemutaran** (`0.75x`–`1.5x`), pengaturan AMOLED/Dynamic Color, serta **Verifikasi Tanda Tangan Digital X.509 Live**.
- **Persistent Mini Player & Full-Screen Now Playing**: Seekbar waveform interaktif, marquee title, kontrol lengkap (*Shuffle*, *Prev*, *Play/Pause*, *Next*, *Repeat*), dan Queue Bottom Sheet.
- **Background Service Media3**: Kontrol notifikasi sistem, layar kunci, headset/Bluetooth, penanganan Audio Focus, dan auto-pause saat kabel audio dilepas (*Becoming Noisy*).

---

## Struktur Direktori

```text
MusicPlayerOffline/
├── README.md                                  # Dokumentasi utama proyek
├── LICENSE                                    # Lisensi MIT — Muhammad Qhiran (Qhiran11)
├── CHANGELOG.md                               # Riwayat rilis terstruktur
├── CONTRIBUTING.md                            # Panduan kontribusi & standar kode
├── .gitignore                                 # Proteksi secret keystore & artefak build
├── .editorconfig                              # Standar format lintas bahasa
├── docs/                                      # Dokumentasi engineering lengkap
│   ├── 01-PRODUCT-REQUIREMENTS.md             # PRD & target performa
│   ├── 02-ARCHITECTURE.md                     # Arsitektur Hybrid Rust-JNI-Android
│   ├── 03-DATABASE-SCHEMA.md                  # Skema SQLite, indeks, & trigger FTS5
│   ├── 04-DEVELOPMENT-PHASES.md               # Tahapan pembuatan terstruktur profesional
│   ├── 05-BUILD-AND-TESTING.md                # Panduan kompilasi, cross-compile & testing
│   ├── 06-DIGITAL-SIGNATURE-AND-RELEASE.md    # Sertifikat Digital Signature & rilis APK
│   └── assets/qpulse-logo.png                 # Logo custom resolusi tinggi (512x512)
├── rust-core/                                 # Rust Core Engine crate (`qpulse-core`)
│   ├── Cargo.toml
│   ├── src/
│   │   ├── lib.rs, error.rs, models.rs
│   │   ├── db.rs                              # SQLite WAL + FTS5 + migrations
│   │   ├── scanner.rs                         # Parallel Rayon + Lofty scanner
│   │   ├── audio_probe.rs                     # Symphonia pure-Rust waveform decoder
│   │   ├── queue.rs                           # Queue & Shuffle/Repeat state machine
│   │   ├── service.rs                         # Thread-safe QPulseEngine facade
│   │   └── jni_bridge.rs                      # Panic-safe Android JNI bridge
│   └── tests/integration_test.rs              # Suite pengujian end-to-end otomatis
├── android-app/                               # Proyek Android Gradle (Kotlin + Compose)
│   ├── settings.gradle.kts, build.gradle.kts
│   ├── gradle/libs.versions.toml              # Gradle Version Catalog
│   └── app/src/main/                          # Manifest, Adaptive Icons, Kotlin/Compose UI
├── signing/                                   # Konfigurasi Digital Signature Release
│   ├── CERTIFICATE_FINGERPRINTS.txt           # Fingerprint publik SHA-256 & SHA-1
│   ├── keystore.properties.example            # Template konfigurasi signing
│   └── (qpulse-release.jks & keystore.properties — gitignored lokal)
└── scripts/                                   # Skrip otomasi build & signing PowerShell
    ├── setup-android-rust.ps1
    ├── generate-keystore.ps1
    ├── build-rust-android.ps1
    └── build-release.ps1
```

---

## Digital Signature Resmi

Aplikasi ini ditandatangani secara kriptografis menggunakan sertifikat RSA 4096-bit (`SHA256withRSA`):

| Field | Nilai |
|---|---|
| **Pemilik / Pengembang** | `Muhammad Qhiran (Qhiran11)` |
| **Email** | `muhammadqhiran@gmail.com` |
| **Subject DN (X.509)** | `CN=Muhammad Qhiran, OU=Qhiran11 Engineering, O=QPulse Music, L=Indonesia, ST=Indonesia, C=ID` |
| **Key Alias** | `qpulse-qhiran11` |
| **Algoritma** | `4096-bit RSA / SHA256withRSA` |
| **SHA-256 Fingerprint** | `F3:25:78:68:67:88:B1:9D:43:A3:54:A0:AE:3A:7A:FE:03:1C:C7:C8:3A:70:B5:A2:AE:43:0F:27:01:77:8A:CD` |
| **SHA-1 Fingerprint** | `C5:0B:28:0A:B2:B5:0A:C8:19:2E:CD:09:C2:CB:28:5F:66:A5:36:99` |

Verifikasi sertifikat dapat dilihat langsung di dalam aplikasi pada menu **Pengaturan → Tentang & Tanda Tangan Digital**, maupun melalui perintah CLI `apksigner verify --print-certs`.

---

## Quick Start Build

```powershell
# 1. Cek kesiapan toolchain (Rust, JDK 17, Android SDK/NDK, Keystore)
powershell -ExecutionPolicy Bypass -File .\scripts\setup-android-rust.ps1

# 2. Jalankan pipeline penuh (Rust Tests -> Cross-Compile .so -> Signed Release APK -> apksigner Verify)
powershell -ExecutionPolicy Bypass -File .\scripts\build-release.ps1
```

Dokumentasi lengkap tiap tahap tersedia di folder [`docs/`](docs/04-DEVELOPMENT-PHASES.md).
#   M u s i c A p p O f f l i n e N o A d s F r e e  
 