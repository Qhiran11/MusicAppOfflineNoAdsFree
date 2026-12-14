# 06 — Digital Signature & Release Security Guide

**Pemilik Sertifikat**: Muhammad Qhiran (Qhiran11)  
**Email**: `muhammadqhiran@gmail.com`  
**Organisasi**: QPulse Music (`Qhiran11 Engineering`)

---

## 1. Spesifikasi Sertifikat Digital Release

Keystore release dibuat menggunakan `keytool` (JDK 17) dengan standar keamanan tinggi **PKCS12 / RSA 4096-bit / SHA256withRSA**:

| Parameter | Nilai |
|---|---|
| **Format Keystore** | `PKCS12` (`signing/qpulse-release.jks`) |
| **Key Alias** | `qpulse-qhiran11` |
| **Key Algorithm** | `RSA 4096-bit` |
| **Signature Algorithm** | `SHA256withRSA` |
| **Subject / Owner DN** | `CN=Muhammad Qhiran, OU=Qhiran11 Engineering, O=QPulse Music, L=Indonesia, ST=Indonesia, C=ID` |
| **Masa Berlaku** | `14 Dec 2026` s.d. `01 May 2054` (10.000 hari) |
| **SHA-256 Fingerprint** | `F3:25:78:68:67:88:B1:9D:43:A3:54:A0:AE:3A:7A:FE:03:1C:C7:C8:3A:70:B5:A2:AE:43:0F:27:01:77:8A:CD` |
| **SHA-1 Fingerprint** | `C5:0B:28:0A:B2:B5:0A:C8:19:2E:CD:09:C2:CB:28:5F:66:A5:36:99` |
| **Skema Signing Android** | APK Signature Scheme v2 (Full APK) & v3 (Key Rotation, `minSdk 26+`) |

---

## 2. Keamanan Penyimpanan Kunci (Secret Hygiene)
- File private key `signing/qpulse-release.jks` dan kredensial `signing/keystore.properties` **secara eksplisit dikecualikan di `.gitignore`** agar tidak pernah terunggah ke repositori publik.
- Hanya file publik yang aman untuk di-commit:
  - `signing/CERTIFICATE_FINGERPRINTS.txt` (berisi hash publik sertifikat saja)
  - `signing/keystore.properties.example` (template konfigurasi tanpa password)
- **Rekomendasi Backup**: Simpan salinan terenkripsi `signing/qpulse-release.jks` dan `signing/keystore.properties` di password manager atau penyimpanan offline pribadi Anda.

---

## 3. Verifikasi Tanda Tangan Digital

### A. Verifikasi via CLI (`apksigner`)
```powershell
& "$env:LOCALAPPDATA\Android\Sdk\build-tools\35.0.0\apksigner.bat" verify --verbose --print-certs android-app\app\build\outputs\apk\release\app-release.apk
```
Pastikan output menampilkan:
- `Verifies`
- `Verified using v2 scheme (APK Signature Scheme v2): true`
- `Verified using v3 scheme (APK Signature Scheme v3): true`
- `Signer #1 certificate DN: CN=Muhammad Qhiran, OU=Qhiran11 Engineering, O=QPulse Music, L=Indonesia, ST=Indonesia, C=ID`
- `Signer #1 certificate SHA-256 digest: f32578686788b19d43a354a0ae3a7afe031cc7c83a70b5a2ae430f2701778acd`

### B. Verifikasi Runtime di Dalam Aplikasi
`SignatureVerifier.kt` membaca sertifikat X.509 aktual dari APK yang sedang berjalan melalui `PackageManager.GET_SIGNING_CERTIFICATES`, menghitung digest SHA-256 secara langsung, dan mencocokkannya dengan `BuildConfig.EXPECTED_SIGNING_SHA256` di menu **Pengaturan → Tentang & Tanda Tangan Digital**.

---

## 4. Regenerasi / Rotasi Keystore
Jika suatu saat Anda perlu membuat ulang keystore baru di mesin lain:
```powershell
powershell -ExecutionPolicy Bypass -File .\scripts\generate-keystore.ps1 -Force
```
