# Panduan Kontribusi & Standar Engineering — QPulse Music

**Maintainer**: Muhammad Qhiran (Qhiran11) `<muhammadqhiran@gmail.com>`

## Standar Kode

### 1. Rust Core (`rust-core/`)
- Ikuti `rustfmt` dan `clippy` tanpa warning.
- Setiap fungsi JNI di `src/jni_bridge.rs` **wajib** dibungkus `catch_unwind` agar error tidak pernah menjatuhkan JVM Android.
- Seluruh perubahan skema SQLite harus menambah versi migrasi baru di `src/db.rs` dan didokumentasikan di `docs/03-DATABASE-SCHEMA.md`.
- Jalankan `cargo test` sebelum melakukan commit.

### 2. Android Kotlin / Compose (`android-app/`)
- Ikuti prinsip Unidirectional Data Flow (`StateFlow` di `QPulseViewModel` → stateless/reusable `@Composable`).
- Operasi I/O dan panggilan JNI Rust wajib berjalan di `Dispatchers.IO` melalui `RustCoreRepository`.
- Jangan menyimpan informasi sensitif (password keystore, file `.jks`, `keystore.properties`) ke dalam repositori Git.

## Alur Verifikasi Sebelum Rilis
1. `cd rust-core && cargo test`
2. `.\scripts\build-rust-android.ps1 -Profile release`
3. `cd android-app && .\gradlew.bat testDebugUnitTest assembleRelease`
4. Verifikasi tanda tangan digital APK dengan `apksigner verify --verbose --print-certs`.
