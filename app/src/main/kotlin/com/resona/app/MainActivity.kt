package com.resona.app

import android.Manifest
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.resona.app.ui.ResonaAppRoot
import com.resona.app.ui.theme.ResonaTheme
import com.resona.app.ui.viewmodel.ResonaViewModel
import com.resona.data.model.ThemePreference

class MainActivity : ComponentActivity() {

    private val viewModel: ResonaViewModel by viewModels {
        val container = (application as ResonaApplication).container
        ResonaViewModel.Factory(
            audioController = container.audioController,
            sceneRepository = container.sceneRepository,
            customSoundRepository = container.customSoundRepository,
            sessionRepository = container.sessionRepository,
            prefsRepository = container.preferencesRepository
        )
    }

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* Media playback works even if notification permission is declined */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Apply exact cached theme to window & system bars BEFORE first frame (zero light->dark flash)
        val initialTheme = (application as ResonaApplication).container.preferencesRepository.getCachedThemeSync()
        applyWindowChrome(initialTheme)

        setContent {
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            LaunchedEffect(uiState.themePreference) {
                applyWindowChrome(uiState.themePreference)
            }
            ResonaTheme(preference = uiState.themePreference) {
                ResonaAppRoot(viewModel = viewModel)
            }
        }

        // Defer permission check until after first frame so startup stays snappy
        window.decorView.post {
            requestNotificationPermissionIfNeeded()
        }
    }

    private fun applyWindowChrome(preference: ThemePreference) {
        val systemDark = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES
        val isDark = when (preference) {
            ThemePreference.DARK -> true
            ThemePreference.LIGHT -> false
            ThemePreference.SYSTEM -> systemDark
        }
        window.decorView.setBackgroundColor(if (isDark) 0xFF1C140E.toInt() else 0xFFF1E8D8.toInt())
        val barStyle = if (isDark) {
            SystemBarStyle.dark(Color.TRANSPARENT)
        } else {
            SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        }
        enableEdgeToEdge(statusBarStyle = barStyle, navigationBarStyle = barStyle)
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }
}
