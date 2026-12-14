// ============================================================================
// QPulse Music — Live APK Cryptographic Digital Signature Verifier
// Author : Muhammad Qhiran (Qhiran11) <muhammadqhiran@gmail.com>
// License: MIT
//
// Reads the live X.509 signing certificate embedded in the installed APK
// and verifies its SHA-256 fingerprint against Muhammad Qhiran's registered
// release signing identity.
// ============================================================================

package com.qhiran.qpulse.core

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import com.qhiran.qpulse.BuildConfig
import com.qhiran.qpulse.model.SignatureStatus
import java.io.ByteArrayInputStream
import java.security.MessageDigest
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate
import java.text.SimpleDateFormat
import java.util.Locale

object SignatureVerifier {

    fun inspect(context: Context): SignatureStatus {
        val dateFormat = SimpleDateFormat("dd MMM yyyy", Locale.getDefault())
        return try {
            val certBytes = extractFirstSignerBytes(context)
            if (certBytes == null) {
                return fallbackStatus("Sertifikat tidak terbaca")
            }

            val factory = CertificateFactory.getInstance("X.509")
            val x509 = factory.generateCertificate(ByteArrayInputStream(certBytes)) as X509Certificate
            val sha256 = digestHex(certBytes, "SHA-256")
            val sha1 = digestHex(certBytes, "SHA-1")
            val expected = BuildConfig.EXPECTED_SIGNING_SHA256.uppercase(Locale.US).trim()

            SignatureStatus(
                authorName = BuildConfig.AUTHOR_SIGNATURE,
                authorEmail = BuildConfig.AUTHOR_EMAIL,
                expectedSha256 = expected,
                actualSha256 = sha256,
                actualSha1 = sha1,
                subjectDn = x509.subjectX500Principal.name,
                issuerDn = x509.issuerX500Principal.name,
                validFrom = dateFormat.format(x509.notBefore),
                validUntil = dateFormat.format(x509.notAfter),
                isReleaseSignatureMatch = sha256.equals(expected, ignoreCase = true),
                isDebugBuild = BuildConfig.DEBUG
            )
        } catch (e: Exception) {
            fallbackStatus(e.message ?: "Gagal membaca sertifikat")
        }
    }

    @Suppress("DEPRECATION")
    private fun extractFirstSignerBytes(context: Context): ByteArray? {
        val pm = context.packageManager
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val pkgInfo = pm.getPackageInfo(
                context.packageName,
                PackageManager.GET_SIGNING_CERTIFICATES
            )
            val signingInfo = pkgInfo.signingInfo ?: return null
            val signers = if (signingInfo.hasMultipleSigners()) {
                signingInfo.apkContentsSigners
            } else {
                signingInfo.signingCertificateHistory
            }
            signers?.firstOrNull()?.toByteArray()
        } else {
            val pkgInfo = pm.getPackageInfo(
                context.packageName,
                PackageManager.GET_SIGNATURES
            )
            pkgInfo.signatures?.firstOrNull()?.toByteArray()
        }
    }

    private fun digestHex(data: ByteArray, algorithm: String): String {
        val digest = MessageDigest.getInstance(algorithm).digest(data)
        return digest.joinToString(":") { byte ->
            String.format(Locale.US, "%02X", byte)
        }
    }

    private fun fallbackStatus(reason: String) = SignatureStatus(
        authorName = BuildConfig.AUTHOR_SIGNATURE,
        authorEmail = BuildConfig.AUTHOR_EMAIL,
        expectedSha256 = BuildConfig.EXPECTED_SIGNING_SHA256,
        actualSha256 = reason,
        actualSha1 = "-",
        subjectDn = BuildConfig.SIGNING_OWNER_DN,
        issuerDn = BuildConfig.SIGNING_OWNER_DN,
        validFrom = "-",
        validUntil = "-",
        isReleaseSignatureMatch = false,
        isDebugBuild = BuildConfig.DEBUG
    )
}
