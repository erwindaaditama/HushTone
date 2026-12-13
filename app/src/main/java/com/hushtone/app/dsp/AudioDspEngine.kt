package com.hushtone.app.dsp

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Process
import android.os.SystemClock
import com.hushtone.app.model.EqualizerMode
import com.hushtone.app.model.EqualizerSettings
import com.hushtone.app.model.GRAPHIC_EQ_FREQUENCIES_HZ
import com.hushtone.app.model.NoiseType
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.tanh

/**
 * Real-time 44,100 Hz PCM 16-bit AudioTrack DSP engine running on a dedicated high-priority audio thread.
 * Supports smooth fade-in / fade-out transitions, smoothed master volume, and live switching between
 * 11-Band Graphic EQ and ordered Parametric EQ (Low Cut -> High Cut -> 4 Parametric Bands).
 */
class AudioDspEngine {

    companion object {
        const val SAMPLE_RATE = 44_100
        const val TIMER_FADE_WINDOW_MS = 10_000L
        const val VOLUME_RAMP_DURATION_MS = 300
        private const val FADE_DURATION_SECONDS = 0.35
        private const val FADE_STEP = 1.0 / (SAMPLE_RATE * FADE_DURATION_SECONDS)
        private const val MS_PER_SAMPLE = 1000.0 / SAMPLE_RATE.toDouble()
        private const val GRAPHIC_BAND_Q = 1.414

        /**
         * Cosine-cubed S-curve across the final 10 seconds:
         * enters at 1.0 with zero slope (no sudden initial drop), tapers evenly through -9 dB
         * at the 5-second midpoint, and reaches exact 0.0 (-inf dB) with zero slope at 0 ms.
         */
        fun computeTimerFadeGain(
            remainingMs: Double,
            windowMs: Double = TIMER_FADE_WINDOW_MS.toDouble()
        ): Double {
            if (remainingMs >= windowMs) return 1.0
            if (remainingMs <= 0.0) return 0.0
            val progress = ((windowMs - remainingMs) / windowMs).coerceIn(0.0, 1.0)
            val c = cos(progress * (PI * 0.5))
            return (c * c * c).coerceIn(0.0, 1.0)
        }

        /**
         * Raised-cosine S-curve interpolation between [startGain] and [endGain] across normalized [progress] in 0..1.
         * Produces click-free 300 ms fade transitions on mute, unmute, and volume-bar taps.
         */
        fun computeVolumeRampGain(
            startGain: Double,
            endGain: Double,
            progress: Double
        ): Double {
            val clampedProgress = progress.coerceIn(0.0, 1.0)
            val eased = 0.5 * (1.0 - cos(PI * clampedProgress))
            return startGain + (endGain - startGain) * eased
        }
    }

    private val noiseGenerator = NoiseGeneratorEngine()

    // 11-Band Graphic EQ filters
    private val graphicFilters = Array(GRAPHIC_EQ_FREQUENCIES_HZ.size) { BiquadFilter() }

    // Parametric EQ filters in strict signal chain order: Low Cut -> High Cut -> Band 1..4
    private val lowCutFilter = BiquadFilter()
    private val highCutFilter = BiquadFilter()
    private val parametricFilters = Array(4) { BiquadFilter() }

    @Volatile
    private var activeNoiseType: NoiseType = NoiseType.PINK

    private val volumeLock = Any()
    private var volumeRequestSeq: Long = 0L
    private var requestedVolume: Double = 0.75
    private var requestedRampMs: Int = 0

    @Volatile
    private var eqEnabled: Boolean = false

    @Volatile
    private var eqMode: EqualizerMode = EqualizerMode.GRAPHIC_11_BAND

    @Volatile
    private var isLoopRunning: Boolean = false

    @Volatile
    private var fadeTarget: Double = 0.0

    @Volatile
    private var timerFadeEndElapsedMs: Long = 0L

    @Volatile
    private var stopCallback: (() -> Unit)? = null

    private var audioThread: Thread? = null
    private val lifecycleLock = Any()

    fun setNoiseType(noiseType: NoiseType) {
        activeNoiseType = noiseType
    }

    fun setMasterVolume(volume: Float, smoothTransition: Boolean = false) {
        val clamped = volume.coerceIn(0f, 1f).toDouble()
        synchronized(volumeLock) {
            requestedVolume = clamped
            requestedRampMs = if (smoothTransition) VOLUME_RAMP_DURATION_MS else 0
            volumeRequestSeq++
        }
    }

    fun setTimerFadeDeadline(endElapsedRealtimeMs: Long) {
        timerFadeEndElapsedMs = endElapsedRealtimeMs.coerceAtLeast(0L)
    }

    fun applyEqualizerSettings(settings: EqualizerSettings) {
        eqEnabled = settings.isEnabled
        eqMode = settings.mode

        // Update 11-Band Graphic EQ Biquad coefficients
        GRAPHIC_EQ_FREQUENCIES_HZ.forEachIndexed { index, freqHz ->
            val gainDb = settings.graphicBandsDb.getOrElse(index) { 0f }.toDouble()
            graphicFilters[index].configurePeaking(
                sampleRate = SAMPLE_RATE.toDouble(),
                freqHz = freqHz.toDouble(),
                q = GRAPHIC_BAND_Q,
                gainDb = gainDb
            )
        }

        // Update Parametric EQ Biquad coefficients: Low Cut -> High Cut -> 4 Bands
        if (settings.lowCut.enabled) {
            lowCutFilter.configureHighPass(
                sampleRate = SAMPLE_RATE.toDouble(),
                freqHz = settings.lowCut.frequencyHz.toDouble(),
                q = settings.lowCut.qFactor.toDouble()
            )
        } else {
            lowCutFilter.configureBypass()
        }

        if (settings.highCut.enabled) {
            highCutFilter.configureLowPass(
                sampleRate = SAMPLE_RATE.toDouble(),
                freqHz = settings.highCut.frequencyHz.toDouble(),
                q = settings.highCut.qFactor.toDouble()
            )
        } else {
            highCutFilter.configureBypass()
        }

        settings.parametricBands.take(4).forEachIndexed { idx, band ->
            if (band.enabled) {
                parametricFilters[idx].configurePeaking(
                    sampleRate = SAMPLE_RATE.toDouble(),
                    freqHz = band.frequencyHz.toDouble(),
                    q = band.qFactor.toDouble(),
                    gainDb = band.gainDb.toDouble()
                )
            } else {
                parametricFilters[idx].configureBypass()
            }
        }
    }

    fun start() {
        synchronized(lifecycleLock) {
            stopCallback = null
            fadeTarget = 1.0
            if (isLoopRunning && audioThread?.isAlive == true) {
                return
            }
            resetFiltersState()
            isLoopRunning = true
            audioThread = Thread(::runAudioLoop, "LuminaNoise-DSP-Thread").apply {
                priority = Thread.MAX_PRIORITY
                start()
            }
        }
    }

    fun stopWithFade(onStopped: (() -> Unit)? = null) {
        synchronized(lifecycleLock) {
            if (!isLoopRunning) {
                onStopped?.invoke()
                return
            }
            stopCallback = onStopped
            fadeTarget = 0.0
        }
    }

    fun releaseImmediate() {
        val threadToJoin: Thread?
        synchronized(lifecycleLock) {
            stopCallback = null
            fadeTarget = 0.0
            isLoopRunning = false
            threadToJoin = audioThread
            audioThread = null
        }
        try {
            threadToJoin?.join(400L)
        } catch (_: InterruptedException) {
            Thread.currentThread().interrupt()
        }
    }

    private fun resetFiltersState() {
        noiseGenerator.reset()
        graphicFilters.forEach { it.resetState() }
        lowCutFilter.resetState()
        highCutFilter.resetState()
        parametricFilters.forEach { it.resetState() }
    }

    private fun runAudioLoop() {
        Process.setThreadPriority(Process.THREAD_PRIORITY_AUDIO)

        val minBufferBytes = AudioTrack.getMinBufferSize(
            SAMPLE_RATE,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(2048)

        val bufferSamples = (minBufferBytes / 2).coerceAtLeast(1024)
        val pcmBuffer = ShortArray(bufferSamples)

        val audioTrack = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(SAMPLE_RATE)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setBufferSizeInBytes(bufferSamples * 2 * 2)
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()

        var fadeEnvelope = 0.0
        var observedVolumeSeq: Long
        var targetVol: Double
        synchronized(volumeLock) {
            observedVolumeSeq = volumeRequestSeq
            targetVol = requestedVolume
        }
        var smoothedVolume = targetVol
        var rampActive = false
        var rampStartGain = targetVol
        var rampEndGain = targetVol
        var rampProgress = 1.0
        var rampStep = 0.0

        val initialDeadlineMs = timerFadeEndElapsedMs
        var smoothedTimerFade = if (initialDeadlineMs > 0L) {
            computeTimerFadeGain((initialDeadlineMs - SystemClock.elapsedRealtime()).toDouble())
        } else {
            1.0
        }

        try {
            audioTrack.play()

            while (isLoopRunning) {
                val noise = activeNoiseType
                val useEq = eqEnabled
                val currentEqMode = eqMode
                val latestSeq: Long
                val latestTargetVol: Double
                val latestRampMs: Int
                synchronized(volumeLock) {
                    latestSeq = volumeRequestSeq
                    latestTargetVol = requestedVolume
                    latestRampMs = requestedRampMs
                }
                if (latestSeq != observedVolumeSeq) {
                    observedVolumeSeq = latestSeq
                    targetVol = latestTargetVol
                    if (latestRampMs > 0) {
                        rampStartGain = smoothedVolume
                        rampEndGain = latestTargetVol
                        rampProgress = 0.0
                        rampStep = 1.0 / (SAMPLE_RATE * (latestRampMs / 1000.0))
                        rampActive = true
                    } else {
                        rampActive = false
                    }
                }
                val targetFade = fadeTarget
                val deadlineMs = timerFadeEndElapsedMs
                val bufferStartRemainingMs = if (deadlineMs > 0L) {
                    (deadlineMs - SystemClock.elapsedRealtime()).toDouble()
                } else {
                    Double.POSITIVE_INFINITY
                }

                var completedFadeOut = false

                for (i in pcmBuffer.indices) {
                    // Smooth fade envelope update
                    if (fadeEnvelope < targetFade) {
                        fadeEnvelope = (fadeEnvelope + FADE_STEP).coerceAtMost(targetFade)
                    } else if (fadeEnvelope > targetFade) {
                        fadeEnvelope = (fadeEnvelope - FADE_STEP).coerceAtLeast(targetFade)
                    }

                    if (targetFade == 0.0 && fadeEnvelope <= 0.0001) {
                        pcmBuffer[i] = 0
                        completedFadeOut = true
                        continue
                    }

                    val targetTimerFade = if (deadlineMs > 0L) {
                        computeTimerFadeGain(bufferStartRemainingMs - i * MS_PER_SAMPLE)
                    } else {
                        1.0
                    }

                    // Mode-aware master volume update: 300ms S-curve on mute/unmute/tap, fast anti-zipper on drag
                    if (rampActive) {
                        rampProgress = (rampProgress + rampStep).coerceAtMost(1.0)
                        smoothedVolume = computeVolumeRampGain(rampStartGain, rampEndGain, rampProgress)
                        if (rampProgress >= 1.0) {
                            smoothedVolume = rampEndGain
                            rampActive = false
                        }
                    } else {
                        smoothedVolume += (targetVol - smoothedVolume) * 0.002
                        if (targetVol == 0.0 && smoothedVolume < 0.00001) {
                            smoothedVolume = 0.0
                        }
                    }

                    smoothedTimerFade += (targetTimerFade - smoothedTimerFade) * 0.002
                    if (targetTimerFade == 0.0 && smoothedTimerFade < 0.00001) {
                        smoothedTimerFade = 0.0
                    }

                    var sample = noiseGenerator.nextSample(noise)

                    if (useEq) {
                        sample = when (currentEqMode) {
                            EqualizerMode.GRAPHIC_11_BAND -> {
                                var s = sample
                                for (bandIdx in graphicFilters.indices) {
                                    s = graphicFilters[bandIdx].processSample(s)
                                }
                                s
                            }

                            EqualizerMode.PARAMETRIC -> {
                                var s = lowCutFilter.processSample(sample)
                                s = highCutFilter.processSample(s)
                                for (bandIdx in parametricFilters.indices) {
                                    s = parametricFilters[bandIdx].processSample(s)
                                }
                                s
                            }
                        }
                    }

                    // Apply master volume, 10s exponential timer fade-out, and start/stop envelope
                    sample *= smoothedVolume * smoothedTimerFade * fadeEnvelope

                    // Soft tanh limiter to protect against digital clipping when EQ bands are boosted
                    val limited = tanh(sample)
                    val pcm16 = (limited * 32767.0).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                    pcmBuffer[i] = pcm16.toShort()
                }

                val written = audioTrack.write(pcmBuffer, 0, pcmBuffer.size, AudioTrack.WRITE_BLOCKING)
                if (written < 0) {
                    break
                }

                if (completedFadeOut && fadeTarget == 0.0) {
                    isLoopRunning = false
                }
            }
        } catch (_: Throwable) {
            // Ensure clean teardown on audio hardware error
        } finally {
            try {
                audioTrack.pause()
                audioTrack.flush()
                audioTrack.stop()
            } catch (_: IllegalStateException) {
                // Ignore if AudioTrack was not initialized
            } finally {
                audioTrack.release()
            }

            val callbackToInvoke: (() -> Unit)?
            synchronized(lifecycleLock) {
                isLoopRunning = false
                audioThread = null
                callbackToInvoke = stopCallback
                stopCallback = null
            }
            callbackToInvoke?.invoke()
        }
    }

    /**
     * Computes the exact combined frequency response (dB) of the currently configured EQ chain
     * for live UI visualization.
     */
    fun computeCombinedResponseDb(freqHz: Double, settings: EqualizerSettings): Double {
        if (!settings.isEnabled) return 0.0
        val sr = SAMPLE_RATE.toDouble()
        return when (settings.mode) {
            EqualizerMode.GRAPHIC_11_BAND -> {
                var totalDb = 0.0
                for (filter in graphicFilters) {
                    totalDb += filter.magnitudeResponseDb(freqHz, sr)
                }
                totalDb
            }

            EqualizerMode.PARAMETRIC -> {
                var totalDb = lowCutFilter.magnitudeResponseDb(freqHz, sr)
                totalDb += highCutFilter.magnitudeResponseDb(freqHz, sr)
                for (filter in parametricFilters) {
                    totalDb += filter.magnitudeResponseDb(freqHz, sr)
                }
                totalDb
            }
        }
    }
}
