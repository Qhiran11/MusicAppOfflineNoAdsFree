# ==============================================================================
# QPulse Music — Development Environment Verification Script
# Author : Muhammad Qhiran (Qhiran11) <muhammadqhiran@gmail.com>
# ==============================================================================

$ErrorActionPreference = "Continue"

Write-Host "=== QPulse Music Environment Check ===" -ForegroundColor Cyan
Write-Host "`n[1/4] Rust Toolchain:" -ForegroundColor Yellow
rustc --version
cargo --version
rustup target list --installed

Write-Host "`n[2/4] Java / JDK:" -ForegroundColor Yellow
Write-Host "JAVA_HOME = $env:JAVA_HOME"
java -version

Write-Host "`n[3/4] Android SDK & NDK:" -ForegroundColor Yellow
$sdk = if ($env:ANDROID_HOME) { $env:ANDROID_HOME } elseif ($env:ANDROID_SDK_ROOT) { $env:ANDROID_SDK_ROOT } else { "$env:LOCALAPPDATA\Android\Sdk" }
Write-Host "SDK Path = $sdk (Exists: $(Test-Path $sdk))"
if (Test-Path "$sdk\ndk") {
    Write-Host "NDKs     = $((Get-ChildItem "$sdk\ndk" -Directory | Select-Object -ExpandProperty Name) -join ', ')"
}
if (Test-Path "$sdk\platforms") {
    Write-Host "Platforms= $((Get-ChildItem "$sdk\platforms" -Directory | Select-Object -ExpandProperty Name) -join ', ')"
}
if (Test-Path "$sdk\build-tools") {
    Write-Host "BuildTool= $((Get-ChildItem "$sdk\build-tools" -Directory | Select-Object -ExpandProperty Name) -join ', ')"
}

Write-Host "`n[4/4] Digital Signature Keystore:" -ForegroundColor Yellow
$repo = Split-Path -Parent $PSScriptRoot
$ks = Join-Path $repo "signing\qpulse-release.jks"
$props = Join-Path $repo "signing\keystore.properties"
Write-Host "Keystore exists   : $(Test-Path $ks)"
Write-Host "Properties exists : $(Test-Path $props)"
