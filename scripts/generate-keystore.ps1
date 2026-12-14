# ==============================================================================
# QPulse Music — Digital Signature Keystore Generator & Inspector
# Author : Muhammad Qhiran (Qhiran11) <muhammadqhiran@gmail.com>
# License: MIT
# ==============================================================================

param(
    [switch]$Force,
    [string]$AuthorName = "Muhammad Qhiran",
    [string]$OrgUnit = "Qhiran11 Engineering",
    [string]$Org = "QPulse Music",
    [string]$AuthorEmail = "muhammadqhiran@gmail.com",
    [string]$KeyAlias = "qpulse-qhiran11"
)

$ErrorActionPreference = "Stop"
$RepoRoot = Split-Path -Parent $PSScriptRoot
$SigningDir = Join-Path $RepoRoot "signing"
$KeystorePath = Join-Path $SigningDir "qpulse-release.jks"
$PropsPath = Join-Path $SigningDir "keystore.properties"
$FingerprintPath = Join-Path $SigningDir "CERTIFICATE_FINGERPRINTS.txt"

$Keytool = if ($env:JAVA_HOME -and (Test-Path "$env:JAVA_HOME\bin\keytool.exe")) {
    "$env:JAVA_HOME\bin\keytool.exe"
} else {
    "keytool"
}

New-Item -ItemType Directory -Force -Path $SigningDir | Out-Null

if ((Test-Path $KeystorePath) -and (-not $Force)) {
    Write-Host "Keystore sudah ada di: $KeystorePath" -ForegroundColor Yellow
    Write-Host "Gunakan parameter -Force jika ingin membuat ulang keystore baru."
    if (Test-Path $FingerprintPath) {
        Write-Host "`n--- Certificate Fingerprints ---" -ForegroundColor Cyan
        Get-Content $FingerprintPath
    }
    exit 0
}

if (Test-Path $KeystorePath) { Remove-Item $KeystorePath -Force }

$chars = 'ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz23456789'
$rng = New-Object System.Security.Cryptography.RNGCryptoServiceProvider
$bytes = New-Object byte[] 24
$rng.GetBytes($bytes)
$password = -join ($bytes | ForEach-Object { $chars[$_ % $chars.Length] })

$dname = "CN=$AuthorName, OU=$OrgUnit, O=$Org, L=Indonesia, ST=Indonesia, C=ID"

& $Keytool -genkeypair -v `
    -keystore $KeystorePath `
    -storetype PKCS12 `
    -keyalg RSA `
    -keysize 4096 `
    -sigalg SHA256withRSA `
    -validity 10000 `
    -alias $KeyAlias `
    -storepass $password `
    -keypass $password `
    -dname $dname

if ($LASTEXITCODE -ne 0) { throw "Gagal membuat keystore." }

$certInfo = & $Keytool -list -v -keystore $KeystorePath -storepass $password -alias $KeyAlias
$certInfo | Out-File -FilePath $FingerprintPath -Encoding utf8

$sha256 = ($certInfo | Select-String "SHA256:\s*(.+)").Matches.Groups[1].Value.Trim()

$propsContent = @"
storeFile=../../signing/qpulse-release.jks
storePassword=$password
keyAlias=$KeyAlias
keyPassword=$password
authorName=$AuthorName (Qhiran11)
authorEmail=$AuthorEmail
expectedSha256=$sha256
"@

[System.IO.File]::WriteAllText($PropsPath, $propsContent)

Write-Host "`nKeystore digital signature berhasil dibuat!" -ForegroundColor Green
Write-Host "Keystore : $KeystorePath"
Write-Host "Owner DN : $dname"
Write-Host "SHA-256  : $sha256" -ForegroundColor Cyan
Write-Host "PENTING  : Backup signing/qpulse-release.jks & signing/keystore.properties di tempat aman (gitignored)." -ForegroundColor Yellow
