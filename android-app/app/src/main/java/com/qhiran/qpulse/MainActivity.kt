// ============================================================================
// QPulse Music — Main Edge-to-Edge Activity & Permission Coordinator
// Author : Muhammad Qhiran (Qhiran11) <muhammadqhiran@gmail.com>
// License: MIT
// ============================================================================

package com.qhiran.qpulse

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.core.content.ContextCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.qhiran.qpulse.ui.QPulseViewModel
import com.qhiran.qpulse.ui.screens.QPulseApp
import com.qhiran.qpulse.ui.theme.QPulseTheme

class MainActivity : ComponentActivity() {

    private val viewModel: QPulseViewModel by viewModels()

    private val permissionsLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        val audioGranted = hasAudioPermission()
        viewModel.onStoragePermissionChanged(audioGranted, triggerAutoScan = audioGranted)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )

        val granted = hasAudioPermission()
        viewModel.onStoragePermissionChanged(granted, triggerAutoScan = granted)

        setContent {
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            QPulseTheme(
                accentSeedColor = uiState.dynamicAccentColor,
                pureBlackAmoled = uiState.amoledPureBlack
            ) {
                QPulseApp(
                    uiState = uiState,
                    viewModel = viewModel,
                    onRequestAudioPermission = ::requestRequiredPermissions,
                    onOpenAppSettings = ::openAppSettings
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.onStoragePermissionChanged(hasAudioPermission(), triggerAutoScan = false)
    }

    private fun hasAudioPermission(): Boolean {
        val perm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_AUDIO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }
        return ContextCompat.checkSelfPermission(this, perm) == PackageManager.PERMISSION_GRANTED
    }

    private fun requestRequiredPermissions() {
        val permissions = mutableListOf<String>()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            permissions += Manifest.permission.READ_MEDIA_AUDIO
            permissions += Manifest.permission.POST_NOTIFICATIONS
        } else {
            permissions += Manifest.permission.READ_EXTERNAL_STORAGE
        }
        permissionsLauncher.launch(permissions.toTypedArray())
    }

    private fun openAppSettings() {
        val intent = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.fromParts("package", packageName, null)
        )
        startActivity(intent)
    }
}
