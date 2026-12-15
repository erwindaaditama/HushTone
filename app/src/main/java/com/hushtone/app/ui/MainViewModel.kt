package com.hushtone.app.ui

import android.app.Application
import android.content.Intent
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.hushtone.app.HushToneApplication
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
import com.hushtone.app.update.DownloadProgress
import com.hushtone.app.update.UpdateCheckResult
import com.hushtone.app.update.UpdateErrorType
import com.hushtone.app.update.UpdateUiState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as HushToneApplication
    private val repository = app.settingsRepository
    private val coordinator = app.coordinator
    private val updateRepository = app.updateRepository

    val dspEngine: AudioDspEngine
        get() = coordinator.dspEngine

    private val _themePreference = MutableStateFlow(ThemePreference.SYSTEM)
    private val _ambientEnabled = MutableStateFlow(true)
    private val _updateState = MutableStateFlow<UpdateUiState>(UpdateUiState.Idle)
    val updateState: StateFlow<UpdateUiState> = _updateState.asStateFlow()

    private var volumeSaveJob: Job? = null
    private var eqSaveJob: Job? = null
    private var updateCheckJob: Job? = null
    private var updateDownloadJob: Job? = null
    private var dismissedAutoPromptTag: String? = null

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
            runCatching { repository.settingsFlow.first() }.getOrNull()?.let { saved ->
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
        checkForUpdates(isManual = false)
    }

    fun checkForUpdates(isManual: Boolean) {
        val currentState = _updateState.value
        if (currentState is UpdateUiState.Downloading) return

        if (!updateRepository.isConfigured()) {
            _updateState.value = UpdateUiState.Unconfigured(showPrompt = isManual)
            return
        }

        if (isManual && currentState is UpdateUiState.Available) {
            _updateState.value = currentState.copy(showPrompt = true)
            return
        }

        if (isManual && currentState is UpdateUiState.ReadyToInstall && currentState.apkFile.exists()) {
            _updateState.value = currentState.copy(
                requiresUnknownSourcesPermission = !updateRepository.canRequestPackageInstalls(),
                showPrompt = true
            )
            return
        }

        updateCheckJob?.cancel()
        updateCheckJob = viewModelScope.launch {
            if (isManual) {
                _updateState.value = UpdateUiState.Checking
            }
            when (val result = updateRepository.fetchLatestUpdate()) {
                UpdateCheckResult.Unconfigured -> {
                    _updateState.value = UpdateUiState.Unconfigured(showPrompt = isManual)
                }
                is UpdateCheckResult.UpToDate -> {
                    _updateState.value = if (isManual) {
                        UpdateUiState.UpToDate(latestVersion = result.latestVersion)
                    } else {
                        UpdateUiState.Idle
                    }
                }
                is UpdateCheckResult.Available -> {
                    val shouldShowPrompt = isManual || result.release.tagName != dismissedAutoPromptTag
                    _updateState.value = UpdateUiState.Available(
                        release = result.release,
                        showPrompt = shouldShowPrompt
                    )
                }
                is UpdateCheckResult.NetworkError -> {
                    _updateState.value = if (isManual) {
                        UpdateUiState.Error(
                            errorType = UpdateErrorType.NETWORK,
                            errorDetail = result.detail,
                            showPrompt = true
                        )
                    } else {
                        UpdateUiState.Idle
                    }
                }
            }
        }
    }

    fun dismissUpdatePrompt() {
        when (val state = _updateState.value) {
            is UpdateUiState.Available -> {
                dismissedAutoPromptTag = state.release.tagName
                _updateState.value = state.copy(showPrompt = false)
            }
            is UpdateUiState.Unconfigured -> {
                _updateState.value = state.copy(showPrompt = false)
            }
            is UpdateUiState.ReadyToInstall -> {
                _updateState.value = state.copy(showPrompt = false)
            }
            is UpdateUiState.Error -> {
                _updateState.value = if (state.release != null) {
                    UpdateUiState.Available(release = state.release, showPrompt = false)
                } else {
                    UpdateUiState.Idle
                }
            }
            else -> Unit
        }
    }

    fun startUpdateDownload(
        onOpenBrowser: (Intent) -> Unit,
        onLaunchInstaller: (Intent) -> Unit
    ) {
        val release = when (val state = _updateState.value) {
            is UpdateUiState.Available -> state.release
            is UpdateUiState.Error -> state.release
            else -> null
        } ?: return

        if (release.apkDownloadUrl.isNullOrBlank()) {
            _updateState.value = UpdateUiState.Available(release = release, showPrompt = false)
            onOpenBrowser(updateRepository.createOpenReleasePageIntent(release.htmlUrl))
            return
        }

        updateDownloadJob?.cancel()
        updateDownloadJob = viewModelScope.launch {
            _updateState.value = UpdateUiState.Downloading(
                release = release,
                downloadedBytes = 0L,
                totalBytes = release.apkSizeBytes
            )
            try {
                updateRepository.downloadApk(release).collect { progress ->
                    when (progress) {
                        is DownloadProgress.InProgress -> {
                            _updateState.value = UpdateUiState.Downloading(
                                release = release,
                                downloadedBytes = progress.downloadedBytes,
                                totalBytes = progress.totalBytes
                            )
                        }
                        is DownloadProgress.Completed -> {
                            val needsPermission = !updateRepository.canRequestPackageInstalls()
                            _updateState.value = UpdateUiState.ReadyToInstall(
                                release = release,
                                apkFile = progress.file,
                                requiresUnknownSourcesPermission = needsPermission
                            )
                            if (!needsPermission) {
                                onLaunchInstaller(updateRepository.createInstallIntent(progress.file))
                            }
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                val summary = listOfNotNull(
                    t::class.simpleName,
                    t.message?.trim()?.takeIf { it.isNotEmpty() }
                ).joinToString(": ").ifBlank { null }
                _updateState.value = UpdateUiState.Error(
                    errorType = UpdateErrorType.DOWNLOAD,
                    release = release,
                    errorDetail = summary,
                    showPrompt = true
                )
            }
        }
    }

    fun cancelUpdateDownload() {
        val state = _updateState.value as? UpdateUiState.Downloading ?: return
        updateDownloadJob?.cancel()
        updateDownloadJob = null
        _updateState.value = UpdateUiState.Available(release = state.release, showPrompt = false)
    }

    fun triggerInstallOrPermission(
        onLaunchInstaller: (Intent) -> Unit,
        onOpenUnknownSources: (Intent) -> Unit,
        onOpenBrowserFallback: (Intent) -> Unit
    ) {
        val state = _updateState.value as? UpdateUiState.ReadyToInstall ?: return
        if (!state.apkFile.exists()) {
            _updateState.value = UpdateUiState.Available(release = state.release, showPrompt = true)
            startUpdateDownload(onOpenBrowserFallback, onLaunchInstaller)
            return
        }

        if (updateRepository.canRequestPackageInstalls()) {
            _updateState.value = state.copy(requiresUnknownSourcesPermission = false)
            onLaunchInstaller(updateRepository.createInstallIntent(state.apkFile))
        } else {
            val settingsIntent = updateRepository.createUnknownSourcesSettingsIntent()
            if (settingsIntent != null) {
                onOpenUnknownSources(settingsIntent)
            } else {
                onOpenBrowserFallback(updateRepository.createOpenReleasePageIntent(state.release.htmlUrl))
            }
        }
    }

    fun openReleasePage(onOpenBrowser: (Intent) -> Unit) {
        val release = when (val state = _updateState.value) {
            is UpdateUiState.Available -> state.release
            is UpdateUiState.ReadyToInstall -> state.release
            is UpdateUiState.Error -> state.release
            else -> null
        } ?: return
        onOpenBrowser(updateRepository.createOpenReleasePageIntent(release.htmlUrl))
    }

    fun onResumeCheckPendingInstallPermission(onLaunchInstaller: (Intent) -> Unit) {
        val state = _updateState.value as? UpdateUiState.ReadyToInstall ?: return
        if (state.requiresUnknownSourcesPermission &&
            state.apkFile.exists() &&
            updateRepository.canRequestPackageInstalls()
        ) {
            _updateState.value = state.copy(requiresUnknownSourcesPermission = false)
            onLaunchInstaller(updateRepository.createInstallIntent(state.apkFile))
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
