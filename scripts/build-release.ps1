# ==============================================================================
# QPulse Music — Full Automated Signed Release Pipeline
# Author : Muhammad Qhiran (Qhiran11) <muhammadqhiran@gmail.com>
# License: MIT
#
# Executes:
#   1. Rust Core unit & integration test suite (`cargo test`)
#   2. Cross-compile Rust `.so` libraries for Android ABIs
#   3. Gradle build signed Release APK (`assembleRelease`)
#   4. Cryptographic verification via Android `apksigner verify --print-certs`
# ==============================================================================

param(
    [switch]$SkipTests,
    [string[]]$Abis = @("arm64-v8a", "armeabi-v7a", "x86_64")
)

$ErrorActionPreference = "Stop"
$RepoRoot = Split-Path -Parent $PSScriptRoot

if (-not $env:JAVA_HOME -or -not (Test-Path "$env:JAVA_HOME\bin\java.exe")) {
    if (Test-Path "C:\Program Files\Java\jdk-17\bin\java.exe") {
        $env:JAVA_HOME = "C:\Program Files\Java\jdk-17"
    }
}

$SdkRoot = if ($env:ANDROID_HOME) { $env:ANDROID_HOME } else { "$env:LOCALAPPDATA\Android\Sdk" }
$env:ANDROID_HOME = $SdkRoot

Write-Host "=====================================================" -ForegroundColor Cyan
Write-Host "  QPulse Music — Signed Release Build Pipeline" -ForegroundColor Cyan
Write-Host "  Author: Muhammad Qhiran (Qhiran11)" -ForegroundColor Cyan
Write-Host "=====================================================" -ForegroundColor Cyan

if (-not $SkipTests) {
    Write-Host "`n[Step 1/4] Running Rust Core test suite..." -ForegroundColor Yellow
    Push-Location (Join-Path $RepoRoot "rust-core")
    try {
        & cargo test
        if ($LASTEXITCODE -ne 0) { throw "Rust tests failed." }
    } finally {
        Pop-Location
    }
}

Write-Host "`n[Step 2/4] Cross-compiling Rust native Android libraries..." -ForegroundColor Yellow
& (Join-Path $RepoRoot "scripts\build-rust-android.ps1") -Profile release -Abis $Abis
if ($LASTEXITCODE -ne 0) { throw "Rust Android build failed." }

Write-Host "`n[Step 3/4] Building Signed Android Release APK..." -ForegroundColor Yellow
Push-Location (Join-Path $RepoRoot "android-app")
try {
    & .\gradlew.bat assembleRelease testDebugUnitTest --no-daemon
    if ($LASTEXITCODE -ne 0) { throw "Gradle build failed." }
} finally {
    Pop-Location
}

$ApkPath = Join-Path $RepoRoot "android-app\app\build\outputs\apk\release\app-release.apk"
if (-not (Test-Path $ApkPath)) {
    throw "Signed APK tidak ditemukan di $ApkPath"
}

Write-Host "`n[Step 4/4] Verifying Digital Signature with apksigner..." -ForegroundColor Yellow
$BuildToolsDir = Get-ChildItem "$SdkRoot\build-tools" -Directory | Sort-Object Name -Descending | Select-Object -First 1
$ApkSigner = Join-Path $BuildToolsDir.FullName "apksigner.bat"
& $ApkSigner verify --verbose --print-certs $ApkPath
if ($LASTEXITCODE -ne 0) { throw "APK signature verification failed!" }

$sizeMb = [Math]::Round((Get-Item $ApkPath).Length / 1MB, 2)
Write-Host "`nRELEASE BUILD & DIGITAL SIGNATURE VERIFIED!" -ForegroundColor Green
Write-Host "APK: $ApkPath ($sizeMb MB)" -ForegroundColor Green
