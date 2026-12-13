package com.hushtone.app.model

import kotlin.math.roundToInt

enum class NoiseType(
    val title: String,
    val subtitle: String
) {
    WHITE(
        title = "White Noise",
        subtitle = "Crisp, steady static that blocks out sudden background noises"
    ),
    PINK(
        title = "Pink Noise",
        subtitle = "Soft, balanced sound like steady rain or rustling leaves"
    ),
    BROWN(
        title = "Brown Noise",
        subtitle = "Deep, warm rumble like a waterfall or distant thunder"
    )
}

enum class EqualizerMode(val label: String) {
    GRAPHIC_11_BAND("GEQ"),
    PARAMETRIC("PEQ")
}

enum class ThemePreference(val label: String) {
    SYSTEM("System"),
    DARK("Dark"),
    LIGHT("Light")
}

val GRAPHIC_EQ_FREQUENCIES_HZ = listOf(
    31f, 62f, 125f, 250f, 500f,
    1000f, 2000f, 4000f, 8000f, 16000f, 20000f
)

fun formatFrequencyLabel(freqHz: Float): String {
    return if (freqHz >= 1000f) {
        val khz = freqHz / 1000f
        if (khz >= 10f || khz % 1f < 0.05f) {
            "${khz.roundToInt()} kHz"
        } else {
            String.format("%.1f kHz", khz)
        }
    } else {
        "${freqHz.roundToInt()} Hz"
    }
}

fun formatFrequencyCompact(freqHz: Float): String {
    return if (freqHz >= 1000f) {
        val khz = freqHz / 1000f
        if (khz % 1f < 0.05f || khz >= 10f) "${khz.roundToInt()}k" else String.format("%.1fk", khz)
    } else {
        "${freqHz.roundToInt()}"
    }
}

data class LowCutConfig(
    val enabled: Boolean = false,
    val frequencyHz: Float = 20f,
    val qFactor: Float = 0.707f
)

data class HighCutConfig(
    val enabled: Boolean = false,
    val frequencyHz: Float = 20000f,
    val qFactor: Float = 0.707f
)

data class ParametricBandConfig(
    val index: Int,
    val enabled: Boolean = true,
    val frequencyHz: Float,
    val gainDb: Float = 0f,
    val qFactor: Float = 1.4f
)

fun defaultParametricBands(): List<ParametricBandConfig> = listOf(
    ParametricBandConfig(index = 0, enabled = true, frequencyHz = 120f, gainDb = 0f, qFactor = 1.2f),
    ParametricBandConfig(index = 1, enabled = true, frequencyHz = 500f, gainDb = 0f, qFactor = 1.4f),
    ParametricBandConfig(index = 2, enabled = true, frequencyHz = 2500f, gainDb = 0f, qFactor = 1.4f),
    ParametricBandConfig(index = 3, enabled = true, frequencyHz = 8000f, gainDb = 0f, qFactor = 1.2f)
)

data class EqualizerSettings(
    val isEnabled: Boolean = false,
    val mode: EqualizerMode = EqualizerMode.GRAPHIC_11_BAND,
    val graphicBandsDb: List<Float> = List(GRAPHIC_EQ_FREQUENCIES_HZ.size) { 0f },
    val lowCut: LowCutConfig = LowCutConfig(),
    val highCut: HighCutConfig = HighCutConfig(),
    val parametricBands: List<ParametricBandConfig> = defaultParametricBands(),
    val selectedParametricBand: Int = 0
)

data class TimerState(
    val isConfigured: Boolean = false,
    val isCounting: Boolean = false,
    val totalDurationMs: Long = 0L,
    val remainingMs: Long = 0L,
    val activePresetMs: Long? = null
) {
    val isRunning: Boolean
        get() = isConfigured
}

fun EqualizerSettings.hasGraphicChanges(): Boolean {
    return graphicBandsDb.any { kotlin.math.abs(it) >= 0.05f }
}

fun EqualizerSettings.hasParametricChanges(): Boolean {
    val defaultLow = LowCutConfig()
    val defaultHigh = HighCutConfig()
    val defaultBands = defaultParametricBands()

    if (lowCut.enabled != defaultLow.enabled ||
        kotlin.math.abs(lowCut.frequencyHz - defaultLow.frequencyHz) >= 0.5f ||
        kotlin.math.abs(lowCut.qFactor - defaultLow.qFactor) >= 0.01f
    ) return true

    if (highCut.enabled != defaultHigh.enabled ||
        kotlin.math.abs(highCut.frequencyHz - defaultHigh.frequencyHz) >= 0.5f ||
        kotlin.math.abs(highCut.qFactor - defaultHigh.qFactor) >= 0.01f
    ) return true

    for (i in 0 until 4) {
        val current = parametricBands.getOrNull(i) ?: continue
        val def = defaultBands[i]
        if (current.enabled != def.enabled ||
            kotlin.math.abs(current.frequencyHz - def.frequencyHz) >= 0.5f ||
            kotlin.math.abs(current.gainDb - def.gainDb) >= 0.05f ||
            kotlin.math.abs(current.qFactor - def.qFactor) >= 0.01f
        ) return true
    }
    return false
}

data class PersistedAppSettings(
    val noiseType: NoiseType = NoiseType.PINK,
    val masterVolume: Float = 0.75f,
    val themePreference: ThemePreference = ThemePreference.SYSTEM,
    val notificationsEnabled: Boolean = true,
    val ambientEnabled: Boolean = true,
    val equalizer: EqualizerSettings = EqualizerSettings()
)

data class AudioUiState(
    val isPlaying: Boolean = false,
    val noiseType: NoiseType = NoiseType.PINK,
    val masterVolume: Float = 0.75f,
    val themePreference: ThemePreference = ThemePreference.SYSTEM,
    val notificationsEnabled: Boolean = true,
    val ambientEnabled: Boolean = true,
    val equalizer: EqualizerSettings = EqualizerSettings(),
    val timer: TimerState = TimerState()
)
