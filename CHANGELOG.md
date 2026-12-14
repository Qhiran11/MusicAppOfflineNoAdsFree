# Changelog — QPulse Music

Format mengacu pada [Keep a Changelog](https://keepachangelog.com/id-ID/1.1.0/) dan [Semantic Versioning](https://semver.org/).

## [1.0.0] - 2026-12-14

**Author & Digital Signer**: Muhammad Qhiran (Qhiran11) `<muhammadqhiran@gmail.com>`

### Added
- **Rust Core Engine (`qpulse-core v1.0.0`)**:
  - Scanner penyimpanan lokal paralel (`walkdir` + `rayon` + `lofty`) dengan incremental diffing dan cache album art FNV-1a deduplikasi.
  - Database SQLite tertanam (`rusqlite` bundled) dengan mode WAL, schema versioning, serta indeks pencarian cepat **FTS5**.
  - Analyzer audio & generator waveform pure-Rust menggunakan **Symphonia** (`MP3`, `FLAC`, `OGG/Vorbis`, `AAC/M4A`, `ALAC`, `WAV`).
  - Engine antrian pemutaran deterministik (shuffle Fisher-Yates reversibel, repeat Off/All/One, reorder, play-next, persistensi posisi terakhir).
  - JNI Bridge panic-safe (`catch_unwind`) dengan amplop respons JSON terstruktur.
  - Suite pengujian integrasi otomatis dengan generator file audio WAV sintetis.
- **Android Native App (`com.qhiran.qpulse`)**:
  - Antarmuka **Jetpack Compose Material 3** bertema AMOLED Dark + Dynamic Color Palette dari cover album aktif.
  - Layar lengkap: Beranda, Pustaka (Lagu, Album, Artis, Folder), Playlist & Favorit, Layar Putar Penuh dengan Waveform Seekbar Symphonia, Mini Player persisten, Pencarian Instan FTS5, Queue Bottom Sheet, dan Pengaturan.
  - Foreground `QPulsePlaybackService` berbasis **AndroidX Media3** (`ExoPlayer` + `MediaSessionService`) + Equalizer 5-Band + Sleep Timer + Kontrol Kecepatan.
  - Logo custom **QPulse Music** (PNG mipmap semua resolusi + Adaptive Icon XML + Monochrome themed icon).
  - **Digital Signature Release**: Keystore RSA 4096-bit (`signing/qpulse-release.jks`), integrasi Gradle `signingConfigs.release`, serta layar verifikasi sertifikat X.509 SHA-256 langsung di dalam aplikasi.
- **Dokumentasi & Otomasi**:
  - 6 dokumen engineering terstruktur di `docs/` dan 4 skrip otomasi PowerShell di `scripts/`.
