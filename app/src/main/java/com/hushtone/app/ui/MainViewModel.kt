package com.hushtone.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.hushtone.app.LuminaNoiseApplication
import com.hushtone.app.dsp.AudioDspEngine
import com.hushtone.app.model.AudioUiState
import com.hushtone.app.model.EqualizerMode
import com.hushtone.app.model.EqualizerSettings
import com.hushtone.app.model.GRAPHIC_EQ_FREQUENCIES_HZ
import com.hushtone.app.model.HighCutConfig
import com.hushtone.app.model.LowCutConfig
import com.hushtone.app.model.NoiseType
import com.hushtone.app.model.ParametricBandConfig
import com.hushtone.app.model.ThemePreference
import com.hushtone.app.model.TimerState
import com.hushtone.app.model.defaultParametricBands
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as LuminaNoiseApplication
    private val repository = app.settingsRepository
    private val coordinator = app.coordinator

    val dspEngine: AudioDspEngine
        get() = coordinator.dspEngine

    private val _themePreference = MutableStateFlow(ThemePreference.SYSTEM)
    private val _ambientEnabled = MutableStateFlow(true)
    private var volumeSaveJob: Job? = null
    private var eqSaveJob: Job? = null

    val uiState: StateFlow<AudioUiState> = combine(
        coordinator.isPlaying,
        coordinator.noiseType,
        coordinator.masterVolume,
        coordinator.equalizer,
        coordinator.timerState,
        coordinator.notificationsEnabled,
        _themePreference,
        _ambientEnabled
    ) { values ->
        val isPlaying = values[0] as Boolean
        val noiseType = values[1] as NoiseType
        val masterVolume = values[2] as Float
        val equalizer = values[3] as EqualizerSettings
        val timer = values[4] as TimerState
        val notificationsEnabled = values[5] as Boolean
        val theme = values[6] as ThemePreference
        val ambientEnabled = values[7] as Boolean

        AudioUiState(
            isPlaying = isPlaying,
            noiseType = noiseType,
            masterVolume = masterVolume,
            themePreference = theme,
            notificationsEnabled = notificationsEnabled,
            ambientEnabled = ambientEnabled,
            equalizer = equalizer,
            timer = timer
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = AudioUiState()
    )

    init {
        viewModelScope.launch {
            val saved = repository.settingsFlow.first()
            _themePreference.value = saved.themePreference
            _ambientEnabled.value = saved.ambientEnabled
            coordinator.applyInitialSettings(
                noiseType = saved.noiseType,
                masterVolume = saved.masterVolume,
                notificationsEnabled = saved.notificationsEnabled,
                equalizer = saved.equalizer
            )
        }
    }

    fun togglePlayStop() {
        coordinator.togglePlayback()
    }

    fun selectNoiseType(noiseType: NoiseType) {
        coordinator.updateNoiseType(noiseType)
        viewModelScope.launch {
            repository.saveNoiseType(noiseType)
        }
    }

    fun setMasterVolume(volume: Float, smoothTransition: Boolean = false) {
        coordinator.updateMasterVolume(volume, smoothTransition = smoothTransition)
        volumeSaveJob?.cancel()
        volumeSaveJob = viewModelScope.launch {
            delay(180L)
            repository.saveMasterVolume(volume)
        }
    }

    fun onPresetTimerTap(presetMs: Long) {
        coordinator.onPresetTimerTap(presetMs)
    }

    fun startCustomTimer(durationMs: Long) {
        coordinator.startCustomTimer(durationMs)
    }

    fun cancelTimer() {
        coordinator.cancelTimer()
    }

    fun setThemePreference(preference: ThemePreference) {
        _themePreference.value = preference
        viewModelScope.launch {
            repository.saveThemePreference(preference)
        }
    }

    fun setNotificationsEnabled(enabled: Boolean) {
        coordinator.updateNotificationsEnabled(enabled)
        viewModelScope.launch {
            repository.saveNotificationsEnabled(enabled)
        }
    }

    fun setAmbientEnabled(enabled: Boolean) {
        _ambientEnabled.value = enabled
        viewModelScope.launch {
            repository.saveAmbientEnabled(enabled)
        }
    }

    fun setEqEnabled(enabled: Boolean) {
        updateEq { it.copy(isEnabled = enabled) }
    }

    fun selectEqMode(mode: EqualizerMode) {
        updateEq { it.copy(mode = mode) }
    }

    fun updateGraphicBand(index: Int, gainDb: Float) {
        updateEq { current ->
            val updated = current.graphicBandsDb.toMutableList()
            if (index in updated.indices) {
                updated[index] = gainDb.coerceIn(-12f, 12f)
            }
            current.copy(graphicBandsDb = updated)
        }
    }

    fun resetGraphicEq() {
        updateEq { current ->
            current.copy(graphicBandsDb = List(GRAPHIC_EQ_FREQUENCIES_HZ.size) { 0f })
        }
    }

    fun updateLowCut(lowCut: LowCutConfig) {
        updateEq { it.copy(lowCut = lowCut) }
    }

    fun updateHighCut(highCut: HighCutConfig) {
        updateEq { it.copy(highCut = highCut) }
    }

    fun selectParametricBand(index: Int) {
        updateEq { it.copy(selectedParametricBand = index.coerceIn(0, 3)) }
    }

    fun updateParametricBand(band: ParametricBandConfig) {
        updateEq { current ->
            val updated = current.parametricBands.map { existing ->
                if (existing.index == band.index) band else existing
            }
            current.copy(parametricBands = updated)
        }
    }

    fun resetParametricEq() {
        updateEq { current ->
            current.copy(
                lowCut = LowCutConfig(),
                highCut = HighCutConfig(),
                parametricBands = defaultParametricBands(),
                selectedParametricBand = 0
            )
        }
    }

    private fun updateEq(transform: (EqualizerSettings) -> EqualizerSettings) {
        val next = transform(coordinator.equalizer.value)
        coordinator.updateEqualizer(next)
        eqSaveJob?.cancel()
        eqSaveJob = viewModelScope.launch {
            delay(180L)
            repository.saveEqualizerSettings(next)
        }
    }
}
