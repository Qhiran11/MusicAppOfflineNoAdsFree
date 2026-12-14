<div align="center">

<img src="docs/assets/qpulse-logo.png" alt="QPulse Music Logo" width="136" />

# QPulse Music

**Pemutar Musik Offline Android Berkecepatan Tinggi • 100% Lokal • Tanpa Iklan**

*Ditenagai Rust Core Engine (`libqpulse_core.so`) dan Antarmuka Native Jetpack Compose Material 3*

[![Version 1.0.0](https://img.shields.io/badge/Version-1.0.0-0EA5E9?style=for-the-badge)](CHANGELOG.md)
[![Android API 26-35](https://img.shields.io/badge/Android-API%2026--35-2E9E5B?style=for-the-badge&logo=android&logoColor=white)](android-app/app/build.gradle.kts)
[![Rust Core Engine](https://img.shields.io/badge/Rust-Core%20Engine-CE422B?style=for-the-badge&logo=rust&logoColor=white)](rust-core/Cargo.toml)
[![Kotlin 2.1](https://img.shields.io/badge/Kotlin-2.1-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white)](android-app/gradle/libs.versions.toml)
[![Jetpack Compose Material 3](https://img.shields.io/badge/Jetpack%20Compose-Material%203-2563EB?style=for-the-badge&logo=jetpackcompose&logoColor=white)](android-app/gradle/libs.versions.toml)

[![100% Offline & Tanpa Iklan](https://img.shields.io/badge/100%25%20Offline-Tanpa%20Iklan-059669?style=for-the-badge)](#keunggulan-utama)
[![SQLite WAL + FTS5](https://img.shields.io/badge/SQLite-WAL%20%2B%20FTS5-0284C7?style=for-the-badge&logo=sqlite&logoColor=white)](docs/03-DATABASE-SCHEMA.md)
[![RSA 4096-bit Signed](https://img.shields.io/badge/Signed-RSA%204096--bit-7C3AED?style=for-the-badge)](#digital-signature-resmi)
[![License: MIT](https://img.shields.io/badge/License-MIT-D97706?style=for-the-badge)](LICENSE)

<br />

[Keunggulan](#keunggulan-utama) &nbsp;•&nbsp;
[Fitur Lengkap](#fitur-lengkap) &nbsp;•&nbsp;
[Arsitektur](#arsitektur-sistem) &nbsp;•&nbsp;
[Tech Stack](#tech-stack--format-audio) &nbsp;•&nbsp;
[Mulai Cepat](#mulai-cepat) &nbsp;•&nbsp;
[Digital Signature](#digital-signature-resmi) &nbsp;•&nbsp;
[Dokumentasi](#dokumentasi-engineering)

</div>

---

## Ringkasan Proyek

**QPulse Music** adalah pemutar musik offline Android yang dirancang untuk kecepatan, stabilitas, dan estetika modern. Komputasi berat—seperti pemindaian penyimpanan lokal secara paralel, ekstraksi tag & artwork, pengindeksan SQLite FTS5, manajemen antrian deterministik, serta dekode waveform audio—dijalankan langsung di **native machine code Rust**, lalu dipadukan dengan pengalaman antarmuka **Android Native Jetpack Compose Material 3** bertema AMOLED Dark + Dynamic Color dan pemutaran latar belakang **AndroidX Media3**.

> [!TIP]
> **100% Offline, Tanpa Iklan, & Tanpa Pelacakan.** Seluruh pemindaian pustaka, database, analisis waveform, hingga verifikasi tanda tangan digital berjalan sepenuhnya lokal di perangkat pengguna.

---

## Keunggulan Utama

| Metrik / Pilar | Target & Kapabilitas | Implementasi Teknis |
| :--- | :--- | :--- |
| **Scan Incremental** | `< 50 ms` (tanpa file baru/berubah) | Parallel `walkdir` + `rayon` + fingerprint `(file_size, modified_at)` |
| **Pencarian Instan** | `< 2 ms` (`< 2.000 µs`) lintas ribuan lagu | SQLite `WAL` + indeks pencarian penuh **FTS5** |
| **Stabilitas JNI** | `0%` crash JVM akibat panic Rust | Isolasi `std::panic::catch_unwind` + amplop JSON `CoreResponse<T>` |
| **Kompatibilitas Android** | Android `8.0` – `15` (`API 26–35`) | Dukungan `16 KB` page alignment + ABI `arm64-v8a`, `armeabi-v7a`, `x86_64` |
| **Keamanan Distribusi** | APK Release bertanda tangan kriptografis | Sertifikat **RSA 4096-bit** (`v1/v2/v3`) + verifikasi X.509 langsung di aplikasi |

---

## Fitur Lengkap

### 1. Rust Core Engine (`rust-core/`)

| Komponen | Pustaka / Teknik | Kemampuan Utama |
| :--- | :--- | :--- |
| **Parallel Storage Scanner** | `walkdir` + `rayon` + `lofty` | Memindai ribuan file audio lintas core CPU sekaligus mengekstrak metadata lengkap (judul, artis, album, tahun, genre, bitrate, sample rate, durasi). |
| **Incremental Diff Scanning** | Fingerprint `(size, mtime)` | Melewati file yang tidak berubah pada pemindaian ulang serta otomatis membersihkan entri file yang telah dihapus. |
| **Deduplicated Artwork Cache** | Hash **FNV-1a 64-bit** | Ekstraksi cover album embedded/folder tanpa duplikasi disk—lagu dalam satu album berbagi satu file cache cover. |
| **Embedded Database** | `rusqlite` (`bundled`) | SQLite relasional dengan migrasi berversi, mode Write-Ahead Logging (**WAL**), indeks komposit, dan pencarian **FTS5**. |
| **Waveform Audio Analyzer** | **Symphonia** (Pure Rust) | Mendekode audio lokal menjadi envelope RMS waveform interaktif untuk seekbar layar *Now Playing* beserta telemetri codec & durasi decode. |
| **Deterministic Queue Engine** | State Machine + SQLite | Shuffle **Fisher-Yates** yang reversibel ke urutan asli, Repeat (`Off`, `All`, `One`), *Play Next*, *Add to Queue*, reorder antrian, dan persistensi posisi terakhir. |
| **Panic-Safe JNI Bridge** | `jni` + `catch_unwind` | Protokol pertukaran data aman berbasis JSON `CoreResponse<T>` lengkap dengan metrik latensi mikrodetik (`elapsed_us`). |

### 2. Android Native UI & Audio (`android-app/`)

#### Navigasi 4 Bagian Utama

| Layar | Ringkasan Fitur |
| :--- | :--- |
| **Beranda** | Sapaan dinamis, *Quick Actions* (*Putar Acak*, *Favorit*, *Pindai Musik*, *Antrian*), carousel *Baru Diputar*, *Sering Diputar*, *Baru Ditambahkan*, serta kartu telemetri performa Rust Engine. |
| **Pustaka** | Tab **Lagu** (6 mode sortir: A–Z, Artis, Album, Terbaru, Durasi, Sering Diputar), **Album** (grid 2 kolom), **Artis**, dan **Folder** penyimpanan lokal. |
| **Playlist & Favorit** | Kartu hero **Favorit**, *Smart Playlists* (*Baru Diputar*, *Sering Diputar*), serta **Playlist Kustom** (buat, ubah nama, hapus, kelola lagu, dan simpan antrian aktif menjadi playlist). |
| **Pengaturan & Tentang** | Pemindaian ulang & benchmark kecepatan Rust, **Equalizer 5-Band**, **Sleep Timer**, kecepatan pemutaran (`0.75x`–`1.5x`), opsi AMOLED/Dynamic Color, dan **Verifikasi Tanda Tangan Digital X.509 Live**. |

#### Pengalaman Pemutaran & Audio

- **AMOLED Dark + Dynamic Color Palette**: Tema gelap `#080A10` (dengan opsi Pure Black `#000000`) yang bertransisi mulus mengikuti warna cover album lagu aktif melalui `androidx.palette`.
- **Persistent Mini Player & Full-Screen Now Playing**: Dilengkapi *Interactive Waveform Seekbar* bertenaga Symphonia, *marquee title*, navigasi *Prev* cerdas (restart saat posisi > 3 detik), kontrol *Shuffle/Repeat*, dan *Queue Bottom Sheet*.
- **Background Playback Service (`Media3`)**: `QPulsePlaybackService` berbasis `ExoPlayer` + `MediaSessionService` untuk kontrol notifikasi sistem, layar kunci, tombol headset/Bluetooth, manajemen *Audio Focus*, dan auto-pause saat perangkat audio dilepas (*Becoming Noisy*).
- **Kontrol Audio Lanjutan**: Hardware **Equalizer 5-Band** (6 preset), **Sleep Timer**, kontrol kecepatan (`0.75x`–`1.5x`), serta dialog spesifikasi teknis file audio.

---

## Arsitektur Sistem

QPulse Music memisahkan lapisan komputasi performa tinggi (**Rust**) dari lapisan pengalaman pengguna (**Kotlin / Compose / Media3**) melalui antarmuka JNI yang terisolasi:

```mermaid
flowchart TB
    subgraph UI["Android Presentation Layer (Kotlin & Jetpack Compose Material 3)"]
        direction LR
        S1["Beranda & Pustaka"]
        S2["Playlist & Favorit"]
        S3["Now Playing + Waveform Canvas"]
        S4["Pengaturan & Verifikasi X.509"]
    end

    subgraph APP["Application & Playback Layer (MVVM + Coroutines)"]
        direction LR
        VM["QPulseViewModel & StateFlow"]
        PC["PlaybackController"]
        SVC["QPulsePlaybackService (Media3 ExoPlayer + 5-Band EQ)"]
        SV["SignatureVerifier (X.509 SHA-256)"]
    end

    subgraph RUST["Rust Core Engine (libqpulse_core.so)"]
        direction LR
        SCAN["Parallel Scanner (walkdir + rayon + lofty)"]
        DB["SQLite WAL + FTS5 (rusqlite bundled)"]
        PROBE["Symphonia Audio Probe (RMS Waveform)"]
        QUEUE["Deterministic QueueManager (Fisher-Yates)"]
    end

    UI -->|"Unidirectional StateFlow"| APP
    APP -->|"Panic-Safe JNI Bridge (JSON CoreResponse)"| RUST
```

> Selengkapnya mengenai keputusan arsitektur (ADR) dan model threading tersedia di [`docs/02-ARCHITECTURE.md`](docs/02-ARCHITECTURE.md).

---

## Tech Stack & Format Audio

### Ringkasan Teknologi

| Layer | Teknologi & Pustaka |
| :--- | :--- |
| **Rust Core (`qpulse-core`)** | Rust Edition 2021, `rusqlite 0.32` (bundled SQLite + FTS5), `rayon 1.10`, `walkdir 2.5`, `lofty 0.22`, `symphonia 0.5`, `serde` / `serde_json`, `jni 0.21` |
| **Android UI** | Kotlin `2.1.0`, Jetpack Compose BOM `2025.04.01`, Material 3, `coil-compose 2.7.0`, `androidx.palette`, `core-splashscreen` |
| **Media & Concurrency** | AndroidX Media3 `1.6.1` (`ExoPlayer`, `MediaSessionService`), `kotlinx-coroutines 1.10.1`, `kotlinx-serialization-json 1.8.0` |
| **Build & Security** | AGP `8.7.3`, JDK 17, Android SDK `35` / NDK `26+`, R8 Minification & Resource Shrinking, RSA 4096-bit APK Signing (`v1/v2/v3`) |

### Format Audio yang Didukung

- **Pemindaian Pustaka & Pemutaran**:
  - *Lossy*: `MP3` `AAC` `M4A` `OGG` `OPUS` `WMA`
  - *Lossless*: `FLAC` `ALAC` `WAV` `AIFF` `WV`
- **Dekode Waveform Pure-Rust (Symphonia)**:
  - `MP3` `FLAC` `OGG/Vorbis` `AAC/M4A` `ALAC` `WAV`

---

## Struktur Proyek

| Direktori / File | Peran |
| :--- | :--- |
| [`rust-core/`](rust-core/) | Crate `qpulse-core`: parallel scanner, SQLite WAL+FTS5, Symphonia waveform probe, queue engine, JNI bridge, & integration tests. |
| [`android-app/`](android-app/) | Proyek Gradle Android (Kotlin + Jetpack Compose Material 3 + Media3 ExoPlayer + Adaptive Icons). |
| [`docs/`](docs/) | 6 dokumen spesifikasi engineering (PRD, Arsitektur, Skema DB, Fase Pengembangan, Build & Test, Digital Signature) + aset logo. |
| [`scripts/`](scripts/) | Skrip otomasi PowerShell untuk pengecekan toolchain, generate keystore, cross-compile Rust `.so`, dan pipeline release APK. |
| [`signing/`](signing/) | Fingerprint publik sertifikat (`CERTIFICATE_FINGERPRINTS.txt`) & template konfigurasi keystore (file `.jks` & rahasia di-gitignore). |

<details>
<summary><strong>Lihat Struktur Direktori Lengkap</strong></summary>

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

</details>

---

## Mulai Cepat

### Prasyarat Toolchain

- **Rust** `>= 1.80` dengan target Android: `aarch64-linux-android`, `armv7-linux-androideabi`, `x86_64-linux-android`
- **JDK 17** (`JAVA_HOME` mengarah ke instalasi JDK 17)
- **Android SDK** (`compileSdk 35`, `build-tools 35.0.0`, dan **NDK 26+ / 27.x**)

### Build Otomatis End-to-End (Windows PowerShell)

```powershell
# 1. Clone repositori
git clone https://github.com/Qhiran11/MusicAppOfflineNoAdsFree.git
cd MusicAppOfflineNoAdsFree

# 2. Cek kesiapan toolchain (Rust, JDK 17, Android SDK/NDK, Keystore)
powershell -ExecutionPolicy Bypass -File .\scripts\setup-android-rust.ps1

# 3. Jalankan pipeline penuh:
#    Rust Tests -> Cross-Compile .so (16 KB aligned) -> Signed Release APK -> apksigner Verify
powershell -ExecutionPolicy Bypass -File .\scripts\build-release.ps1
```

<details>
<summary><strong>Build & Pengujian Manual Per Tahap</strong></summary>

```powershell
# 1. Jalankan suite pengujian Rust Core (scanner, SQLite FTS5, queue, Symphonia waveform)
cd rust-core
cargo test -- --nocapture
cd ..

# 2. Cross-compile libqpulse_core.so untuk arm64-v8a, armeabi-v7a, dan x86_64
powershell -ExecutionPolicy Bypass -File .\scripts\build-rust-android.ps1 -Profile release

# 3. Unit test Kotlin & build APK Android
cd android-app
.\gradlew.bat testDebugUnitTest
.\gradlew.bat assembleDebug
.\gradlew.bat assembleRelease
```

**Lokasi Output APK:**
- **Debug APK**: `android-app/app/build/outputs/apk/debug/app-debug.apk`
- **Signed Release APK**: `android-app/app/build/outputs/apk/release/app-release.apk`

</details>

---

## Digital Signature Resmi

Rilis resmi **QPulse Music** ditandatangani secara kriptografis menggunakan sertifikat **PKCS12 / RSA 4096-bit (`SHA256withRSA`)** dengan skema APK Signature v1, v2, dan v3:

| Field | Nilai |
| :--- | :--- |
| **Pemilik / Pengembang** | `Muhammad Qhiran (Qhiran11)` |
| **Email** | `muhammadqhiran@gmail.com` |
| **Subject DN (X.509)** | `CN=Muhammad Qhiran, OU=Qhiran11 Engineering, O=QPulse Music, L=Indonesia, ST=Indonesia, C=ID` |
| **Key Alias** | `qpulse-qhiran11` |
| **Algoritma** | `4096-bit RSA / SHA256withRSA` |
| **Masa Berlaku** | `14 Dec 2026` – `01 May 2054` (10.000 hari) |
| **SHA-256 Fingerprint** | `F3:25:78:68:67:88:B1:9D:43:A3:54:A0:AE:3A:7A:FE:03:1C:C7:C8:3A:70:B5:A2:AE:43:0F:27:01:77:8A:CD` |
| **SHA-1 Fingerprint** | `C5:0B:28:0A:B2:B5:0A:C8:19:2E:CD:09:C2:CB:28:5F:66:A5:36:99` |

> [!NOTE]
> Keaslian sertifikat dapat diverifikasi langsung di dalam aplikasi melalui **Pengaturan → Tentang & Tanda Tangan Digital**, atau via CLI menggunakan:
>
> ```powershell
> apksigner verify --verbose --print-certs android-app\app\build\outputs\apk\release\app-release.apk
> ```
>
> Detail lengkap mengenai manajemen keystore dan keamanan rilis tersedia di [`docs/06-DIGITAL-SIGNATURE-AND-RELEASE.md`](docs/06-DIGITAL-SIGNATURE-AND-RELEASE.md).

---

## Dokumentasi Engineering

| Dokumen | Deskripsi |
| :--- | :--- |
| [`01-PRODUCT-REQUIREMENTS.md`](docs/01-PRODUCT-REQUIREMENTS.md) | Visi produk, daftar kebutuhan fungsional (FR-01 s.d. FR-12), dan target performa. |
| [`02-ARCHITECTURE.md`](docs/02-ARCHITECTURE.md) | Arsitektur Hybrid Rust–JNI–Android, keputusan desain (ADR), dan threading model. |
| [`03-DATABASE-SCHEMA.md`](docs/03-DATABASE-SCHEMA.md) | Skema relasional SQLite, indeks komposit, migrasi versi, dan trigger FTS5. |
| [`04-DEVELOPMENT-PHASES.md`](docs/04-DEVELOPMENT-PHASES.md) | Tahapan pengembangan terstruktur dari engine inti hingga rilis APK. |
| [`05-BUILD-AND-TESTING.md`](docs/05-BUILD-AND-TESTING.md) | Panduan lengkap kompilasi, cross-compile NDK, dan pengujian otomatis. |
| [`06-DIGITAL-SIGNATURE-AND-RELEASE.md`](docs/06-DIGITAL-SIGNATURE-AND-RELEASE.md) | Spesifikasi sertifikat X.509, secret hygiene, dan verifikasi rilis. |
| [`CHANGELOG.md`](CHANGELOG.md) | Riwayat perubahan dan rilis berdasarkan Keep a Changelog & SemVer. |
| [`CONTRIBUTING.md`](CONTRIBUTING.md) | Standar kode Rust & Kotlin/Compose serta checklist verifikasi sebelum rilis. |

---

<div align="center">

Dirilis di bawah lisensi **[MIT](LICENSE)**  
Dibuat & Ditandatangani Secara Digital oleh **Muhammad Qhiran (Qhiran11)** · [muhammadqhiran@gmail.com](mailto:muhammadqhiran@gmail.com)

</div>
