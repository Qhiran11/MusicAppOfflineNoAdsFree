# 02 — System Architecture Specification

**Proyek**: QPulse Music  
**Author**: Muhammad Qhiran (Qhiran11) `<muhammadqhiran@gmail.com>`

---

## 1. Arsitektur Hybrid (Rust Core Engine + Android Native UI)

QPulse Music memisahkan tanggung jawab secara tegas antara **Native Performance Layer (Rust)** dan **Platform Experience Layer (Kotlin / Jetpack Compose / Media3)**:

```text
+-------------------------------------------------------------------------+
|                    ANDROID PRESENTATION LAYER (Kotlin)                  |
|  Jetpack Compose Material 3 • AMOLED Dynamic Theme • Palette Extraction |
|  [Home] [Library: Songs/Albums/Artists/Folders] [Playlists] [Settings]  |
|  [Persistent MiniPlayer] [Full-Screen NowPlaying + Waveform Canvas]     |
+------------------------------------+------------------------------------+
                                     | Unidirectional StateFlow (MVVM)
+------------------------------------v------------------------------------+
|                      APPLICATION & PLAYBACK LAYER                       |
|  QPulseViewModel  <--->  PlaybackController  <--->  QPulsePlaybackSvc   |
|  SignatureVerifier (X.509)       |                 (Media3 ExoPlayer +  |
|  RustCoreRepository (IO Coroutines)                MediaSession + EQ)   |
+------------------------------------+------------------------------------+
                                     | Panic-Safe JNI Bridge (JSON DTO)
+------------------------------------v------------------------------------+
|                   RUST CORE ENGINE (`libqpulse_core.so`)                |
|  +------------------+  +------------------+  +-----------------------+  |
|  | Parallel Scanner |  | SQLite WAL+FTS5  |  | Symphonia Audio Probe |  |
|  | walkdir + rayon  |  | rusqlite bundled |  | Pure-Rust Decoder &   |  |
|  | lofty tags + art |  | versioned schema |  | RMS Waveform Peaks    |  |
|  +------------------+  +------------------+  +-----------------------+  |
|  +-------------------------------------------------------------------+  |
|  | Deterministic QueueManager (Fisher-Yates Shuffle, Repeat, Persist)|  |
|  +-------------------------------------------------------------------+  |
+-------------------------------------------------------------------------+
```

## 2. Alasan Keputusan Arsitektur (ADR)

### ADR-01: Mengapa Rust Core + Kotlin Compose (bukan Pure Rust UI)?
1. **Kecepatan di Tempat yang Paling Berpengaruh**: Operasi CPU/I/O berat (traversing direktori, dekode ID3/FLAC/MP4 tags, ekstraksi gambar cover, pengindeksan SQLite FTS5, dekode waveform audio) dieksekusi di native machine code Rust dengan `opt-level = 3`, `LTO`, dan paralelisme multi-thread `rayon`.
2. **Pengalaman Android 100% Autentik**: Jetpack Compose + Media3 memberikan animasi 60/120fps native, Dynamic Color Material 3, gesture back prediktif Android 15, notifikasi media lockscreen standar OS, integrasi kontrol Bluetooth/headset, serta kompatibilitas AudioFocus penuh.

### ADR-02: Protokol JNI JSON Envelope (`CoreResponse<T>`)
Seluruh komunikasi `Kotlin <-> Rust` menggunakan amplop JSON terstruktur:
```json
{
  "ok": true,
  "data": { ... },
  "elapsed_us": 184
}
```
- **Keamanan**: Tidak ada raw pointer manual yang bocor ke JVM; seluruh panic Rust ditangkap `std::panic::catch_unwind`.
- **Observabilitas**: Setiap panggilan mengembalikan metrik latensi aktual dalam mikrodetik (`elapsed_us`).

### ADR-03: Threading Model
- **Main Thread (UI)**: Eksklusif untuk rendering Compose dan interaksi sentuhan.
- **Coroutines `Dispatchers.IO`**: Menjalankan seluruh panggilan JNI ke Rust Core.
- **Rayon Thread Pool (di dalam Rust)**: Memparalelkan parsing metadata ratusan/ribuan file audio lintas seluruh core prosesor perangkat.
- **Media3 Playback Looper**: Menangani buffer audio, hardware offload, dan sesi audio latar belakang tanpa terganggu lifecycle Activity.
