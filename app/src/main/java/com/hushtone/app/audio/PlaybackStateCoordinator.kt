package com.hushtone.app.audio

import android.content.Context
import android.content.Intent
import android.os.SystemClock
import androidx.core.content.ContextCompat
import com.hushtone.app.dsp.AudioDspEngine
import com.hushtone.app.model.EqualizerSettings
import com.hushtone.app.model.NoiseType
import com.hushtone.app.model.TimerState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Application-scoped coordinator bridging Jetpack Compose ViewModel, real-time AudioDspEngine,
 * Play/Stop-synchronized sleep timer countdown, and optional NoisePlaybackService foreground notifications.
 */
class PlaybackStateCoordinator(private val appContext: Context) {

    val dspEngine = AudioDspEngine()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private val _noiseType = MutableStateFlow(NoiseType.PINK)
    val noiseType: StateFlow<NoiseType> = _noiseType.asStateFlow()

    private val _masterVolume = MutableStateFlow(0.75f)
    val masterVolume: StateFlow<Float> = _masterVolume.asStateFlow()

    private val _equalizer = MutableStateFlow(EqualizerSettings())
    val equalizer: StateFlow<EqualizerSettings> = _equalizer.asStateFlow()

    private val _timerState = MutableStateFlow(TimerState())
    val timerState: StateFlow<TimerState> = _timerState.asStateFlow()

    private val _notificationsEnabled = MutableStateFlow(true)
    val notificationsEnabled: StateFlow<Boolean> = _notificationsEnabled.asStateFlow()

    private var timerJob: Job? = null
    private var timerEndElapsedMs: Long = 0L
    private var presetResetArmed: Boolean = false
    private var isForegroundServiceActive: Boolean = false

    fun applyInitialSettings(
        noiseType: NoiseType,
        masterVolume: Float,
        notificationsEnabled: Boolean,
        equalizer: EqualizerSettings
    ) {
        _noiseType.value = noiseType
        _masterVolume.value = masterVolume
        _notificationsEnabled.value = notificationsEnabled
        _equalizer.value = equalizer
        dspEngine.setNoiseType(noiseType)
        dspEngine.setMasterVolume(masterVolume)
        dspEngine.applyEqualizerSettings(equalizer)
    }

    fun updateNoiseType(noiseType: NoiseType) {
        _noiseType.value = noiseType
        dspEngine.setNoiseType(noiseType)
    }

    fun updateMasterVolume(volume: Float, smoothTransition: Boolean = false) {
        val clamped = volume.coerceIn(0f, 1f)
        _masterVolume.value = clamped
        dspEngine.setMasterVolume(clamped, smoothTransition = smoothTransition)
    }

    fun updateEqualizer(settings: EqualizerSettings) {
        _equalizer.value = settings
        dspEngine.applyEqualizerSettings(settings)
    }

    fun updateNotificationsEnabled(enabled: Boolean) {
        _notificationsEnabled.value = enabled
        if (_isPlaying.value) {
            if (enabled && !isForegroundServiceActive) {
                isForegroundServiceActive = true
                val intent = Intent(appContext, NoisePlaybackService::class.java).apply {
                    action = NoisePlaybackService.ACTION_START
                }
                ContextCompat.startForegroundService(appContext, intent)
            } else if (!enabled && isForegroundServiceActive) {
                isForegroundServiceActive = false
                sendServiceAction(NoisePlaybackService.ACTION_DETACH_KEEP_AUDIO)
            }
        }
    }

    fun togglePlayback() {
        if (_isPlaying.value) {
            stopPlayback()
        } else {
            startPlayback()
        }
    }

    fun startPlayback() {
        if (_isPlaying.value) return
        _isPlaying.value = true
        val currentTimer = _timerState.value
        val hasActiveTimer = currentTimer.isConfigured && currentTimer.remainingMs > 0L
        val endElapsedMs = if (hasActiveTimer) {
            SystemClock.elapsedRealtime() + currentTimer.remainingMs
        } else {
            0L
        }
        dspEngine.setNoiseType(_noiseType.value)
        dspEngine.setMasterVolume(_masterVolume.value)
        dspEngine.setTimerFadeDeadline(endElapsedMs)
        dspEngine.applyEqualizerSettings(_equalizer.value)

        if (_notificationsEnabled.value) {
            isForegroundServiceActive = true
            val intent = Intent(appContext, NoisePlaybackService::class.java).apply {
                action = NoisePlaybackService.ACTION_START
            }
            ContextCompat.startForegroundService(appContext, intent)
        } else {
            isForegroundServiceActive = false
            dspEngine.start()
        }

        if (hasActiveTimer) {
            startCountdownLoop(initialEndElapsedMs = endElapsedMs)
        }
    }

    fun stopPlayback() {
        if (!_isPlaying.value) return
        _isPlaying.value = false
        pauseCountdownIfRunning()

        if (isForegroundServiceActive) {
            isForegroundServiceActive = false
            sendServiceAction(NoisePlaybackService.ACTION_STOP)
        } else {
            dspEngine.stopWithFade()
        }
    }

    internal fun markStoppedFromService() {
        _isPlaying.value = false
        isForegroundServiceActive = false
        pauseCountdownIfRunning()
    }

    fun onPresetTimerTap(presetMs: Long) {
        val current = _timerState.value
        if (!current.isConfigured || current.activePresetMs != presetMs) {
            presetResetArmed = false
            configureTimer(durationMs = presetMs, activePresetMs = presetMs)
        } else if (!presetResetArmed) {
            presetResetArmed = true
            configureTimer(durationMs = presetMs, activePresetMs = presetMs)
        } else {
            cancelTimer()
        }
    }

    fun startCustomTimer(durationMs: Long) {
        if (durationMs <= 0L) return
        presetResetArmed = false
        configureTimer(durationMs = durationMs, activePresetMs = null)
    }

    private fun configureTimer(durationMs: Long, activePresetMs: Long?) {
        if (durationMs <= 0L) return
        timerJob?.cancel()
        timerJob = null

        if (_isPlaying.value) {
            val endElapsedMs = SystemClock.elapsedRealtime() + durationMs
            timerEndElapsedMs = endElapsedMs
            dspEngine.setTimerFadeDeadline(endElapsedMs)
            _timerState.value = TimerState(
                isConfigured = true,
                isCounting = true,
                totalDurationMs = durationMs,
                remainingMs = durationMs,
                activePresetMs = activePresetMs
            )
            launchCountdownTicker()
        } else {
            timerEndElapsedMs = 0L
            dspEngine.setTimerFadeDeadline(0L)
            _timerState.value = TimerState(
                isConfigured = true,
                isCounting = false,
                totalDurationMs = durationMs,
                remainingMs = durationMs,
                activePresetMs = activePresetMs
            )
        }
    }

    private fun startCountdownLoop(initialEndElapsedMs: Long? = null) {
        val current = _timerState.value
        if (!current.isConfigured || current.remainingMs <= 0L) return

        timerJob?.cancel()
        val now = SystemClock.elapsedRealtime()
        timerEndElapsedMs = initialEndElapsedMs ?: (now + current.remainingMs)
        dspEngine.setTimerFadeDeadline(timerEndElapsedMs)
        _timerState.value = current.copy(isCounting = true)
        launchCountdownTicker()
    }

    private fun launchCountdownTicker() {
        timerJob = scope.launch {
            while (isActive) {
                delay(250L)
                val remaining = (timerEndElapsedMs - SystemClock.elapsedRealtime()).coerceAtLeast(0L)
                _timerState.value = _timerState.value.copy(
                    isConfigured = remaining > 0L,
                    isCounting = remaining > 0L,
                    remainingMs = remaining
                )
                if (remaining <= 0L) {
                    presetResetArmed = false
                    _timerState.value = TimerState()
                    if (_isPlaying.value) {
                        stopPlayback()
                    }
                    break
                }
            }
        }
    }

    private fun pauseCountdownIfRunning() {
        val current = _timerState.value
        if (!current.isConfigured || !current.isCounting) return
        timerJob?.cancel()
        timerJob = null
        val remaining = (timerEndElapsedMs - SystemClock.elapsedRealtime()).coerceAtLeast(0L)
        if (remaining <= 0L) {
            presetResetArmed = false
            _timerState.value = TimerState()
        } else {
            _timerState.value = current.copy(
                isCounting = false,
                remainingMs = remaining
            )
        }
    }

    fun cancelTimer() {
        timerJob?.cancel()
        timerJob = null
        presetResetArmed = false
        dspEngine.setTimerFadeDeadline(0L)
        _timerState.value = TimerState()
    }

    private fun sendServiceAction(actionName: String) {
        val intent = Intent(appContext, NoisePlaybackService::class.java).apply {
            action = actionName
        }
        try {
            appContext.startService(intent)
        } catch (_: IllegalStateException) {
            // Service may not be running while backgrounded
        }
    }
}
