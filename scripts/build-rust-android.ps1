# ==============================================================================
# QPulse Music — Rust to Android Cross-Compilation Script (NDK Direct)
# Author : Muhammad Qhiran (Qhiran11) <muhammadqhiran@gmail.com>
# License: MIT
#
# Builds `libqpulse_core.so` for Android ABIs using Android NDK Clang directly
# (works out-of-the-box without external `cargo-ndk` binary) and installs them
# into `android-app/app/src/main/jniLibs/<abi>/libqpulse_core.so`.
# ==============================================================================

param(
    [ValidateSet("release", "debug")]
    [string]$Profile = "release",
    [string[]]$Abis = @("arm64-v8a", "armeabi-v7a", "x86_64"),
    [int]$ApiLevel = 26
)

$ErrorActionPreference = "Stop"

$RepoRoot = Split-Path -Parent $PSScriptRoot
$RustDir = Join-Path $RepoRoot "rust-core"
$JniLibsDir = Join-Path $RepoRoot "android-app\app\src\main\jniLibs"

# 1. Locate Android SDK & highest installed NDK
$SdkRoot = $env:ANDROID_HOME
if (-not $SdkRoot) { $SdkRoot = $env:ANDROID_SDK_ROOT }
if (-not $SdkRoot) { $SdkRoot = Join-Path $env:LOCALAPPDATA "Android\Sdk" }
if (-not (Test-Path $SdkRoot)) {
    throw "Android SDK tidak ditemukan. Set ANDROID_HOME atau install di $SdkRoot"
}

$NdkBase = Join-Path $SdkRoot "ndk"
if (-not (Test-Path $NdkBase)) {
    throw "Android NDK tidak ditemukan di $NdkBase"
}
$NdkDir = Get-ChildItem $NdkBase -Directory | Sort-Object Name -Descending | Select-Object -First 1
if (-not $NdkDir) {
    throw "Tidak ada versi NDK terpasang di $NdkBase"
}

$ToolchainBin = Join-Path $NdkDir.FullName "toolchains\llvm\prebuilt\windows-x86_64\bin"
if (-not (Test-Path $ToolchainBin)) {
    throw "NDK LLVM toolchain tidak ditemukan di $ToolchainBin"
}

Write-Host "=== QPulse Rust Android Cross-Compiler ===" -ForegroundColor Cyan
Write-Host "NDK      : $($NdkDir.FullName)"
Write-Host "Profile  : $Profile"
Write-Host "API Level: $ApiLevel"
Write-Host "ABIs     : $($Abis -join ', ')"

# Preserve proxy TLS config if present
if ($env:SSL_CERT_FILE) {
    $env:CARGO_HTTP_CAINFO = $env:SSL_CERT_FILE
    $env:CARGO_HTTP_CHECK_REVOKE = "false"
}

$AbiMap = @{
    "arm64-v8a" = @{
        RustTarget = "aarch64-linux-android"
        ClangPrefix = "aarch64-linux-android$ApiLevel"
        CargoEnvKey = "AARCH64_LINUX_ANDROID"
        CcEnvKey = "aarch64_linux_android"
    }
    "armeabi-v7a" = @{
        RustTarget = "armv7-linux-androideabi"
        ClangPrefix = "armv7a-linux-androideabi$ApiLevel"
        CargoEnvKey = "ARMV7_LINUX_ANDROIDEABI"
        CcEnvKey = "armv7_linux_androideabi"
    }
    "x86_64" = @{
        RustTarget = "x86_64-linux-android"
        ClangPrefix = "x86_64-linux-android$ApiLevel"
        CargoEnvKey = "X86_64_LINUX_ANDROID"
        CcEnvKey = "x86_64_linux_android"
    }
}

$ArExe = Join-Path $ToolchainBin "llvm-ar.exe"
$RanlibExe = Join-Path $ToolchainBin "llvm-ranlib.exe"

Push-Location $RustDir
try {
    foreach ($abi in $Abis) {
        if (-not $AbiMap.ContainsKey($abi)) {
            throw "ABI tidak didukung: $abi"
        }
        $cfg = $AbiMap[$abi]
        $target = $cfg.RustTarget
        $clangCmd = Join-Path $ToolchainBin "$($cfg.ClangPrefix)-clang.cmd"
        $clangExe = Join-Path $ToolchainBin "clang.exe"

        if (-not (Test-Path $clangCmd)) {
            throw "NDK Clang wrapper tidak ditemukan: $clangCmd"
        }

        Write-Host "`n---> Building $abi ($target)..." -ForegroundColor Yellow

        # Configure Cargo linker & `cc` crate compiler/archiver for bundled SQLite
        Set-Item -Path "env:CARGO_TARGET_$($cfg.CargoEnvKey)_LINKER" -Value $clangCmd
        Set-Item -Path "env:CC_$($cfg.CcEnvKey)" -Value $clangCmd
        Set-Item -Path "env:AR_$($cfg.CcEnvKey)" -Value $ArExe
        Set-Item -Path "env:RANLIB_$($cfg.CcEnvKey)" -Value $RanlibExe
        # Ensure 16 KB page alignment for Android 15+ compliance
        Set-Item -Path "env:CARGO_TARGET_$($cfg.CargoEnvKey)_RUSTFLAGS" -Value "-C link-arg=-Wl,-z,max-page-size=16384"

        $cargoArgs = @("build", "--target", $target)
        if ($Profile -eq "release") {
            $cargoArgs += "--release"
        }

        & cargo @cargoArgs
        if ($LASTEXITCODE -ne 0) {
            throw "Cargo build gagal untuk target $target"
        }

        $soSrc = Join-Path $RustDir "target\$target\$Profile\libqpulse_core.so"
        if (-not (Test-Path $soSrc)) {
            throw "Output library tidak ditemukan: $soSrc"
        }

        $abiDestDir = Join-Path $JniLibsDir $abi
        New-Item -ItemType Directory -Force -Path $abiDestDir | Out-Null
        $soDest = Join-Path $abiDestDir "libqpulse_core.so"
        Copy-Item -Path $soSrc -Destination $soDest -Force

        $sizeMb = [Math]::Round((Get-Item $soDest).Length / 1MB, 2)
        Write-Host "     OK -> $soDest ($sizeMb MB)" -ForegroundColor Green
    }
}
finally {
    Pop-Location
}

Write-Host "`nSemua native library Rust Android berhasil dibangun!" -ForegroundColor Green
