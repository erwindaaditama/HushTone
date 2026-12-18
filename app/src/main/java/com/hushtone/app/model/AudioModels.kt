package com.hushtone.app.model

import kotlin.math.roundToInt
import kotlin.math.roundToLong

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

const val SLEEP_TIMER_MAX_HOURS = 12L
const val SLEEP_TIMER_MAX_MINUTES = 720
const val SLEEP_TIMER_MAX_SECONDS = SLEEP_TIMER_MAX_HOURS * 3_600L
const val SLEEP_TIMER_MAX_MS = SLEEP_TIMER_MAX_SECONDS * 1_000L

const val SLEEP_TIMER_PRESET_15M_MS = 15L * 60_000L
const val SLEEP_TIMER_PRESET_30M_MS = 30L * 60_000L
const val SLEEP_TIMER_PRESET_1H_MS = 60L * 60_000L
const val SLEEP_TIMER_PRESET_2H_MS = 120L * 60_000L

val SLEEP_TIMER_PRESET_DURATIONS_MS = listOf(
    SLEEP_TIMER_PRESET_15M_MS,
    SLEEP_TIMER_PRESET_30M_MS,
    SLEEP_TIMER_PRESET_1H_MS,
    SLEEP_TIMER_PRESET_2H_MS
)

val SLEEP_TIMER_SLIDER_STOPS_MS = listOf(
    0L,
    5L * 60_000L,
    10L * 60_000L,
    15L * 60_000L,
    30L * 60_000L,
    45L * 60_000L,
    60L * 60_000L,
    120L * 60_000L,
    180L * 60_000L,
    300L * 60_000L,
    480L * 60_000L,
    600L * 60_000L,
    720L * 60_000L
)

fun sleepTimerDurationToFraction(durationMs: Long): Float {
    if (durationMs <= 0L) return 0f
    if (durationMs >= SLEEP_TIMER_MAX_MS) return 1f
    val lastIdx = SLEEP_TIMER_SLIDER_STOPS_MS.lastIndex
    for (i in 0 until lastIdx) {
        val low = SLEEP_TIMER_SLIDER_STOPS_MS[i]
        val high = SLEEP_TIMER_SLIDER_STOPS_MS[i + 1]
        if (durationMs in low..high) {
            val localT = (durationMs - low).toFloat() / (high - low).toFloat()
            return ((i + localT) / lastIdx.toFloat()).coerceIn(0f, 1f)
        }
    }
    return 1f
}

fun sleepTimerFractionToStopIndex(fraction: Float): Int {
    val lastIdx = SLEEP_TIMER_SLIDER_STOPS_MS.lastIndex
    return (fraction.coerceIn(0f, 1f) * lastIdx.toFloat())
        .roundToInt()
        .coerceIn(0, lastIdx)
}

fun sleepTimerNextStopMs(currentDurationMs: Long): Long {
    val clamped = currentDurationMs.coerceIn(0L, SLEEP_TIMER_MAX_MS)
    return SLEEP_TIMER_SLIDER_STOPS_MS.firstOrNull { it > clamped } ?: SLEEP_TIMER_MAX_MS
}

fun sleepTimerPrevStopMs(currentDurationMs: Long): Long {
    val clamped = currentDurationMs.coerceIn(0L, SLEEP_TIMER_MAX_MS)
    return SLEEP_TIMER_SLIDER_STOPS_MS.lastOrNull { it < clamped } ?: 0L
}

fun matchingSleepTimerPresetMs(durationMs: Long): Long? =
    SLEEP_TIMER_PRESET_DURATIONS_MS.firstOrNull { it == durationMs }

fun formatSleepTimerScaleMark(durationMs: Long): String {
    if (durationMs <= 0L) return "0"
    val totalSeconds = (durationMs / 1000.0).roundToLong().coerceIn(1L, SLEEP_TIMER_MAX_SECONDS)
    val hours = totalSeconds / 3_600L
    val minutes = (totalSeconds % 3_600L) / 60L
    val seconds = totalSeconds % 60L

    return when {
        hours > 0L -> if (minutes == 0L) "${hours}h" else "${hours}h${minutes}m"
        minutes > 0L -> if (seconds == 0L) "${minutes}m" else "${minutes}m${seconds}s"
        else -> "${seconds}s"
    }
}

fun buildSleepTimerCountdownScaleLabels(totalDurationMs: Long): List<Pair<Int, String>> {
    val safeTotalMs = totalDurationMs.coerceIn(0L, SLEEP_TIMER_MAX_MS)
    val majorStopIndices = listOf(0, 3, 6, 9, 12)
    return majorStopIndices.map { stopIndex ->
        val markMs = if (stopIndex == 0) {
            0L
        } else {
            (safeTotalMs.toDouble() * (stopIndex / 12.0)).roundToLong()
        }
        stopIndex to formatSleepTimerScaleMark(markMs)
    }
}

fun formatCompactSleepTimerDuration(durationMs: Long): String {
    if (durationMs <= 0L) return "Off"
    val totalSeconds = ((durationMs + 999L) / 1000L).coerceIn(1L, SLEEP_TIMER_MAX_SECONDS)
    val hours = totalSeconds / 3_600L
    val minutes = (totalSeconds % 3_600L) / 60L
    val seconds = totalSeconds % 60L

    return when {
        hours > 0L -> String.format(java.util.Locale.US, "%dh %02dm %02ds", hours, minutes, seconds)
        minutes > 0L -> String.format(java.util.Locale.US, "%dm %02ds", minutes, seconds)
        else -> "${seconds}s"
    }
}

data class TimerState(
    val isConfigured: Boolean = false,
    val isCounting: Boolean = false,
    val totalDurationMs: Long = 0L,
    val remainingMs: Long = 0L,
    val activePresetMs: Long? = null
)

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
