# 01 — Product Requirements Document (PRD)

**Produk**: QPulse Music (Offline Android Music Player)  
**Versi**: 1.0.0  
**Pemilik & Pengembang**: Muhammad Qhiran (Qhiran11) `<muhammadqhiran@gmail.com>`

---

## 1. Visi Produk
Membangun aplikasi pemutar musik offline Android dengan kecepatan pemindaian, pencarian, dan respons UI kelas flagship menggunakan **Rust** sebagai mesin inti (*core engine*) yang dikombinasikan dengan antarmuka **Android Native Jetpack Compose Material 3**.

## 2. Kebutuhan Fungsional (Functional Requirements)

| ID | Kategori | Kebutuhan | Status |
|---|---|---|---|
| FR-01 | Storage & Scanner | Membaca seluruh audio lokal (`MP3, FLAC, M4A, AAC, OGG, OPUS, WAV, ALAC, AIFF, WMA`) secara paralel & incremental | Implemented |
| FR-02 | Metadata & Cover | Ekstraksi otomatis judul, artis, album, tahun, genre, bitrate, sample rate, durasi, serta cover album embedded/folder | Implemented |
| FR-03 | Database Lokal | Database SQLite terstruktur untuk lagu, playlist, antrian, favorit, riwayat pemutaran, dan preferensi | Implemented |
| FR-04 | Pencarian Cepat | Pencarian instan lintas judul, artis, album, dan genre dengan SQLite FTS5 | Implemented |
| FR-05 | Kontrol Pemutaran | Pilih musik, Play/Pause, Next/Prev cerdas (restart > 3 detik), Seekbar Waveform interaktif, Shuffle, Repeat (Off/All/One) | Implemented |
| FR-06 | Manajemen Antrian | Lihat antrian, lompat lagu, *Play Next*, *Add to Queue*, ubah urutan (naik/turun), hapus item, simpan antrian jadi playlist | Implemented |
| FR-07 | Favorit & Playlist | Tandai/hapus favorit, daftar favorit khusus, smart playlist (*Baru Diputar*, *Sering Diputar*), CRUD playlist kustom | Implemented |
| FR-08 | Navigasi Pustaka | Pengelompokan pustaka berdasarkan Lagu (+ 6 mode sortir), Album, Artis, dan Folder penyimpanan lokal | Implemented |
| FR-09 | Pemutaran Latar | Foreground `MediaSessionService` dengan notifikasi kontrol media, lockscreen, Bluetooth, Audio Focus, & headphone-unplug pause | Implemented |
| FR-10 | Fitur Audio Tambahan | Equalizer 5-Band (6 preset), Sleep Timer, kontrol kecepatan pemutaran (`0.75x`–`1.5x`), dan dialog spesifikasi teknis audio | Implemented |
| FR-11 | Branding & Identitas | Logo custom QPulse Music (Adaptive Icon + Mipmap semua densitas) & tema AMOLED Dark + Dynamic Color Album Art | Implemented |
| FR-12 | Digital Signature | Penandatanganan APK rilis dengan sertifikat RSA 4096-bit milik Muhammad Qhiran + verifikasi SHA-256 langsung di UI aplikasi | Implemented |

## 3. Target Non-Fungsional (Performance & Reliability)
- **Kecepatan Scan Incremental**: < 50 ms saat tidak ada file baru/berubah.
- **Kecepatan Pencarian FTS5**: < 2 ms (< 2.000 µs) untuk ribuan lagu.
- **Stabilitas JNI**: 0% crash JVM akibat panic Rust berkat isolasi `catch_unwind`.
- **Kompatibilitas Android**: `minSdk 26` (Android 8.0+) hingga `targetSdk 35` (Android 15), mendukung alignment halaman 16 KB (`max-page-size=16384`) untuk perangkat Android 15+ modern.
- **Keamanan Distribusi**: APK Release ditandatangani dengan skema v1 + v2 + v3 menggunakan kunci RSA 4096-bit (`SHA256withRSA`).
