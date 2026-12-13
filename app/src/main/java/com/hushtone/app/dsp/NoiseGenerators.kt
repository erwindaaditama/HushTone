package com.hushtone.app.dsp

import com.hushtone.app.model.NoiseType

/**
 * Lock-free, high-speed mathematical noise generators running completely in memory.
 * Output amplitudes are RMS-balanced across White, Pink, and Brown noise so switching
 * noise types feels smooth and comfortable without sudden volume jumps.
 */
class NoiseGeneratorEngine {

    // XorShift64* PRNG state (seeded with non-zero entropy)
    private var prngState: Long = System.nanoTime() xor 0x61C8864680B583EBL

    // Paul Kellet's 7-stage Pink Noise IIR state
    private var b0 = 0.0
    private var b1 = 0.0
    private var b2 = 0.0
    private var b3 = 0.0
    private var b4 = 0.0
    private var b5 = 0.0
    private var b6 = 0.0

    // Leaky Brown Noise integrator state
    private var brownLast = 0.0

    private fun nextUniformBipolar(): Double {
        var x = prngState
        if (x == 0L) x = 0x5DEECE66DL
        x = x xor (x ushr 12)
        x = x xor (x shl 25)
        x = x xor (x ushr 27)
        prngState = x
        val value = (x * 0x2545F4914F6CDD1DL)
        // Map signed 64-bit integer to [-1.0, 1.0]
        return (value shr 11) * (1.0 / 4503599627370496.0)
    }

    fun nextSample(noiseType: NoiseType): Double {
        val white = nextUniformBipolar()
        return when (noiseType) {
            NoiseType.WHITE -> {
                // Comfortable RMS headroom for white noise
                white * 0.24
            }

            NoiseType.PINK -> {
                b0 = 0.99886 * b0 + white * 0.0555179
                b1 = 0.99332 * b1 + white * 0.0750759
                b2 = 0.96900 * b2 + white * 0.1538520
                b3 = 0.86650 * b3 + white * 0.3104856
                b4 = 0.55000 * b4 + white * 0.5329522
                b5 = -0.7616 * b5 - white * 0.0168980
                val pink = b0 + b1 + b2 + b3 + b4 + b5 + b6 + white * 0.5362
                b6 = white * 0.115926
                pink * 0.078
            }

            NoiseType.BROWN -> {
                // Leaky integrator (-6 dB/octave) preventing DC drift, boosted (~+5.2 dB)
                // so perceived loudness matches White Noise across human hearing and mobile speakers.
                brownLast = (brownLast + 0.022 * white) * 0.9965
                if (brownLast > 1.5) brownLast = 1.5
                if (brownLast < -1.5) brownLast = -1.5
                brownLast * 1.65
            }
        }
    }

    fun reset() {
        b0 = 0.0
        b1 = 0.0
        b2 = 0.0
        b3 = 0.0
        b4 = 0.0
        b5 = 0.0
        b6 = 0.0
        brownLast = 0.0
    }
}
