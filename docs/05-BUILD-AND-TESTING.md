# 05 — Panduan Build, Cross-Compile & Pengujian

**Proyek**: QPulse Music  
**Author**: Muhammad Qhiran (Qhiran11) `<muhammadqhiran@gmail.com>`

---

## 1. Prasyarat Toolchain
- **Rust**: `rustc >= 1.80` (teruji pada `rustc 1.100.1`) dengan target Android:
  - `aarch64-linux-android`
  - `armv7-linux-androideabi`
  - `x86_64-linux-android`
- **JDK**: Java 17 (`JAVA_HOME=C:\Program Files\Java\jdk-17`)
- **Android SDK**: `compileSdk 35`, `build-tools 35.0.0`, `NDK 27.x` (atau NDK 26+)

Cek kesiapan lingkungan kapan saja dengan:
```powershell
powershell -ExecutionPolicy Bypass -File .\scripts\setup-android-rust.ps1
```

---

## 2. Pengujian Rust Core (Host Native)
Menjalankan seluruh pengujian scanner paralel, SQLite WAL + FTS5, playlist, antrian, persistensi, dan decoding waveform Symphonia:
```powershell
cd rust-core
cargo test -- --nocapture
```

---

## 3. Cross-Compile Rust Core ke Android (`.so`)
Skrip otomatis mendeteksi Android NDK terbaru, mengonfigurasi Clang linker + `llvm-ar` untuk kompilasi `libsqlite3-sys` & Rust `cdylib`, menerapkan 16 KB page alignment, dan menyalin hasil `.so` ke `android-app/app/src/main/jniLibs/`:
```powershell
powershell -ExecutionPolicy Bypass -File .\scripts\build-rust-android.ps1 -Profile release
```

---

## 4. Build & Pengujian Android (Gradle)
```powershell
cd android-app
# Menjalankan unit test Kotlin JVM
.\gradlew.bat testDebugUnitTest

# Membangun APK Debug
.\gradlew.bat assembleDebug

# Membangun APK Release (R8 minified + Signed dengan Digital Signature Muhammad Qhiran)
.\gradlew.bat assembleRelease
```

Lokasi keluaran APK:
- Debug APK: `android-app/app/build/outputs/apk/debug/app-debug.apk`
- Signed Release APK: `android-app/app/build/outputs/apk/release/app-release.apk`

---

## 5. Pipeline Otomatis End-to-End (1 Perintah)
```powershell
powershell -ExecutionPolicy Bypass -File .\scripts\build-release.ps1
```
Perintah ini menjalankan: `cargo test` → `build-rust-android.ps1` → `gradlew assembleRelease testDebugUnitTest` → `apksigner verify --verbose --print-certs`.
