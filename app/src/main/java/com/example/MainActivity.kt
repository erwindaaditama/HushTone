package com.example

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalView
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.model.ThemePreference
import com.example.ui.LuminaNoiseScreen
import com.example.ui.MainViewModel
import com.example.ui.theme.LuminaNoiseTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val viewModel: MainViewModel = viewModel()
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()

            val systemDark = isSystemInDarkTheme()
            val useDarkTheme = when (uiState.themePreference) {
                ThemePreference.SYSTEM -> systemDark
                ThemePreference.DARK -> true
                ThemePreference.LIGHT -> false
            }

            val view = LocalView.current
            if (!view.isInEditMode) {
                SideEffect {
                    val window = this@MainActivity.window
                    val insetsController = WindowCompat.getInsetsController(window, view)
                    insetsController.isAppearanceLightStatusBars = !useDarkTheme
                    insetsController.isAppearanceLightNavigationBars = !useDarkTheme
                }
            }

            val playNotificationPermissionLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.RequestPermission()
            ) { _ ->
                // Start playback whether permission is granted or denied so audio always works
                viewModel.togglePlayStop()
            }

            val toggleNotificationPermissionLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.RequestPermission()
            ) { granted ->
                viewModel.setNotificationsEnabled(granted)
            }

            LuminaNoiseTheme(themePreference = uiState.themePreference) {
                LuminaNoiseScreen(
                    uiState = uiState,
                    dspEngine = viewModel.dspEngine,
                    onTogglePlayStop = {
                        if (!uiState.isPlaying &&
                            uiState.notificationsEnabled &&
                            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                        ) {
                            val granted = ContextCompat.checkSelfPermission(
                                this@MainActivity,
                                Manifest.permission.POST_NOTIFICATIONS
                            ) == PackageManager.PERMISSION_GRANTED
                            if (!granted) {
                                playNotificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                viewModel.togglePlayStop()
                            }
                        } else {
                            viewModel.togglePlayStop()
                        }
                    },
                    onSelectNoiseType = viewModel::selectNoiseType,
                    onVolumeChange = viewModel::setMasterVolume,
                    onPresetTimerTap = viewModel::onPresetTimerTap,
                    onStartCustomTimer = viewModel::startCustomTimer,
                    onCancelTimer = viewModel::cancelTimer,
                    onToggleEqEnabled = viewModel::setEqEnabled,
                    onSelectEqMode = viewModel::selectEqMode,
                    onGraphicBandChange = viewModel::updateGraphicBand,
                    onResetGraphicEq = viewModel::resetGraphicEq,
                    onUpdateLowCut = viewModel::updateLowCut,
                    onUpdateHighCut = viewModel::updateHighCut,
                    onSelectParametricBand = viewModel::selectParametricBand,
                    onUpdateParametricBand = viewModel::updateParametricBand,
                    onResetParametricEq = viewModel::resetParametricEq,
                    onSelectTheme = viewModel::setThemePreference,
                    onToggleNotifications = { enabled ->
                        if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            val granted = ContextCompat.checkSelfPermission(
                                this@MainActivity,
                                Manifest.permission.POST_NOTIFICATIONS
                            ) == PackageManager.PERMISSION_GRANTED
                            if (!granted) {
                                toggleNotificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                viewModel.setNotificationsEnabled(true)
                            }
                        } else {
                            viewModel.setNotificationsEnabled(enabled)
                        }
                    },
                    onToggleAmbient = viewModel::setAmbientEnabled
                )
            }
        }
    }
}
