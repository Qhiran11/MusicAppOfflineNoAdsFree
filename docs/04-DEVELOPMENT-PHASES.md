# 04 — Tahapan Pembuatan Terstruktur (Engineering Phases)

**Proyek**: QPulse Music  
**Pengembang**: Muhammad Qhiran (Qhiran11) `<muhammadqhiran@gmail.com>`

Dokumen ini mencatat tahapan pembuatan aplikasi dari awal hingga APK rilis bertanda tangan digital secara sistematis dan profesional.

---

## Fase 1 — Perancangan & Penyiapan Infrastruktur Proyek
- Pemilihan arsitektur **Hybrid Rust Core + Android Native UI (Jetpack Compose Material 3)**.
- Penyiapan struktur monorepo terpisah (`rust-core/`, `android-app/`, `docs/`, `signing/`, `scripts/`).
- Konfigurasi `.gitignore` (proteksi penuh atas file kunci `.jks` dan kredensial signing), `.editorconfig`, dan lisensi `MIT` atas nama Muhammad Qhiran (Qhiran11).
- Pemasangan target stdlib cross-compile Rust untuk Android (`aarch64-linux-android`, `armv7-linux-androideabi`, `x86_64-linux-android`) dan verifikasi Android SDK 35 + NDK 27 + JDK 17.

## Fase 2 — Branding, Logo Custom & Identitas Digital Signature
- Perancangan & pembuatan logo custom **QPulse Music** bergaya AMOLED obsidian dengan emblem geometris `Q` + equalizer pulse + tombol play berlapis gradien cyan–violet–magenta.
- Generasi aset ikon lengkap: PNG resolusi tinggi (`docs/assets/qpulse-logo.png`, `drawable-nodpi/qpulse_brand_logo.png`), mipmap semua densitas (`mdpi`–`xxxhdpi` kotak & bulat), serta **Android Adaptive Icon XML** (`ic_launcher_background`, `ic_launcher_foreground`, `ic_launcher_monochrome`).
- Pembuatan **Android Release Keystore** (`signing/qpulse-release.jks`, PKCS12, RSA 4096-bit, `SHA256withRSA`, berlaku 10.000 hari) dengan Subject DN resmi Muhammad Qhiran serta ekstraksi publik `signing/CERTIFICATE_FINGERPRINTS.txt`.

## Fase 3 — Implementasi & Pengujian Rust Core Engine (`rust-core/`)
- Implementasi modul `error.rs` (`QPulseError` & `CoreResponse<T>`) dan `models.rs` (seluruh DTO domain).
- Implementasi layer persistensi `db.rs` menggunakan `rusqlite` (bundled SQLite 3, WAL mode, mmap, skema migrasi v1, indeks komposit, virtual table **FTS5** + 3 trigger sinkronisasi).
- Implementasi parallel local storage scanner `scanner.rs` (`walkdir` + `rayon` + `lofty`) dengan incremental diff `(file_size, modified_at)` dan cache album art FNV-1a deduplikasi.
- Implementasi pure-Rust audio waveform decoder `audio_probe.rs` menggunakan **Symphonia**.
- Implementasi deterministic `QueueManager` (`queue.rs`) untuk antrian, shuffle reversibel, repeat, reorder, dan persistensi lintas restart.
- Implementasi `service.rs` (`QPulseEngine`) dan panic-safe JNI Bridge `jni_bridge.rs`.
- Verifikasi otomatis melalui `cargo test` (`tests/integration_test.rs`) dengan generator WAV sintetis — **seluruh siklus lulus 100%**.

## Fase 4 — Cross-Compilation Native Android Libraries
- Penulisan skrip `scripts/build-rust-android.ps1` yang mengonfigurasi NDK 27 LLVM Clang + `llvm-ar` + alignment halaman 16 KB (`-Wl,-z,max-page-size=16384`).
- Kompilasi release (`opt-level = 3`, `lto = "thin"`, `strip = "symbols"`) menghasilkan:
  - `arm64-v8a/libqpulse_core.so`
  - `armeabi-v7a/libqpulse_core.so`
  - `x86_64/libqpulse_core.so`

## Fase 5 — Arsitektur Android & Layanan Pemutaran Media3
- Implementasi `RustCoreBridge` (JNI), `RustCoreRepository` (Coroutines `Dispatchers.IO`), dan `SignatureVerifier` (inspeksi sertifikat X.509 APK secara live).
- Implementasi `QPulsePlaybackService` (`MediaSessionService` + `ExoPlayer` + AudioFocus + BecomingNoisy + Hardware 5-Band Equalizer `AudioEffect`).
- Implementasi `PlaybackController` dan `QPulseViewModel` (Unidirectional `StateFlow`, Palette ekstraksi warna dinamis album art, Sleep Timer, Playback Speed).

## Fase 6 — Antarmuka Jetpack Compose Material 3
- Pembuatan tema AMOLED Dark + animasi transisi warna dinamis (`Color.kt`, `Type.kt`, `Theme.kt`).
- Pembuatan komponen autentik pemutar musik: `AlbumArtwork`, `WaveformSeekBar` (Canvas interaktif), `TrackRow` (indikator equalizer animasi), `MiniPlayerBar`, `QueueBottomSheet`, `TrackOptionsSheet`, `SearchOverlay` (FTS5 mikrodetik), serta dialog Equalizer, Sleep Timer, Playlist, dan Info Audio.
- Pembuatan layar lengkap: `HomeScreen`, `LibraryScreen` (+ `CollectionDetailScreen`), `PlaylistsScreen`, `NowPlayingScreen`, `SettingsAboutScreen`, dan `QPulseApp`.

## Fase 7 — Dokumentasi, Build Release & Verifikasi Kriptografis
- Penyusunan dokumentasi teknis lengkap (`README.md`, `CHANGELOG.md`, `CONTRIBUTING.md`, `docs/01`–`06`) dan 4 skrip otomasi PowerShell.
- Eksekusi Gradle unit tests (`testDebugUnitTest`), build APK Debug & **Signed Release APK** (`assembleRelease` dengan R8 shrinking), serta verifikasi tanda tangan digital menggunakan Android `apksigner verify --verbose --print-certs`.
