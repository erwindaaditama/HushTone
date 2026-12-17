package com.hushtone.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalView
import androidx.core.content.ContextCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hushtone.app.model.ThemePreference
import com.hushtone.app.ui.HushToneScreen
import com.hushtone.app.ui.MainViewModel
import com.hushtone.app.ui.theme.HushToneTheme

class MainActivity : ComponentActivity() {
    private val mainViewModel: MainViewModel by viewModels()

    override fun onResume() {
        super.onResume()
        mainViewModel.onResumeCheckPendingInstallPermission(::launchIntentSafely)
    }

    private fun launchIntentSafely(intent: Intent) {
        runCatching { startActivity(intent) }
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        val coordinator = (application as HushToneApplication).coordinator
        return when (keyCode) {
            KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> {
                coordinator.togglePlayback()
                true
            }
            KeyEvent.KEYCODE_MEDIA_PLAY -> {
                if (!coordinator.isPlaying.value) coordinator.startPlayback()
                true
            }
            KeyEvent.KEYCODE_MEDIA_STOP,
            KeyEvent.KEYCODE_MEDIA_PAUSE -> {
                if (coordinator.isPlaying.value) coordinator.stopPlayback()
                true
            }
            else -> super.onKeyDown(keyCode, event)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val viewModel = mainViewModel
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            val updateState by viewModel.updateState.collectAsStateWithLifecycle()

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

            HushToneTheme(
                themePreference = uiState.themePreference,
                noiseType = uiState.noiseType
            ) {
                HushToneScreen(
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
                    onToggleAmbient = viewModel::setAmbientEnabled,
                    updateState = updateState,
                    onCheckForUpdates = { viewModel.checkForUpdates(isManual = true) },
                    onConfirmUpdate = {
                        viewModel.startUpdateDownload(
                            onOpenBrowser = ::launchIntentSafely,
                            onLaunchInstaller = ::launchIntentSafely
                        )
                    },
                    onCancelUpdateDownload = viewModel::cancelUpdateDownload,
                    onDismissUpdatePrompt = viewModel::dismissUpdatePrompt,
                    onInstallOrPermission = {
                        viewModel.triggerInstallOrPermission(
                            onLaunchInstaller = ::launchIntentSafely,
                            onOpenUnknownSources = ::launchIntentSafely,
                            onOpenBrowserFallback = ::launchIntentSafely
                        )
                    },
                    onOpenReleasePage = {
                        viewModel.openReleasePage(onOpenBrowser = ::launchIntentSafely)
                    }
                )
            }
        }
    }
}
