package com.hushtone.app.dsp

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin

/**
 * 64-bit Double-precision Biquad IIR filter implementing Robert Bristow-Johnson's Audio EQ Cookbook
 * with Transposed Direct Form II topology for numerical stability at low frequencies (e.g. 31 Hz).
 */
class BiquadFilter {

    private data class Coefficients(
        val b0: Double = 1.0,
        val b1: Double = 0.0,
        val b2: Double = 0.0,
        val a1: Double = 0.0,
        val a2: Double = 0.0,
        val isBypass: Boolean = true
    )

    @Volatile
    private var coeffs: Coefficients = Coefficients()

    // Delay state variables accessed exclusively on the audio render thread
    private var z1: Double = 0.0
    private var z2: Double = 0.0

    fun configureBypass() {
        coeffs = Coefficients(isBypass = true)
    }

    fun configurePeaking(sampleRate: Double, freqHz: Double, q: Double, gainDb: Double) {
        if (gainDb > -0.02 && gainDb < 0.02) {
            configureBypass()
            return
        }
        val clampedFreq = freqHz.coerceIn(15.0, sampleRate * 0.48)
        val clampedQ = q.coerceIn(0.2, 16.0)
        val a = 10.0.pow(gainDb / 40.0)
        val omega = 2.0 * PI * clampedFreq / sampleRate
        val sinOmega = sin(omega)
        val cosOmega = cos(omega)
        val alpha = sinOmega / (2.0 * clampedQ)

        val b0 = 1.0 + alpha * a
        val b1 = -2.0 * cosOmega
        val b2 = 1.0 - alpha * a
        val a0 = 1.0 + alpha / a
        val a1 = -2.0 * cosOmega
        val a2 = 1.0 - alpha / a

        coeffs = Coefficients(
            b0 = b0 / a0,
            b1 = b1 / a0,
            b2 = b2 / a0,
            a1 = a1 / a0,
            a2 = a2 / a0,
            isBypass = false
        )
    }

    fun configureHighPass(sampleRate: Double, freqHz: Double, q: Double) {
        val clampedFreq = freqHz.coerceIn(15.0, sampleRate * 0.48)
        val clampedQ = q.coerceIn(0.3, 10.0)
        val omega = 2.0 * PI * clampedFreq / sampleRate
        val sinOmega = sin(omega)
        val cosOmega = cos(omega)
        val alpha = sinOmega / (2.0 * clampedQ)

        val b0 = (1.0 + cosOmega) / 2.0
        val b1 = -(1.0 + cosOmega)
        val b2 = (1.0 + cosOmega) / 2.0
        val a0 = 1.0 + alpha
        val a1 = -2.0 * cosOmega
        val a2 = 1.0 - alpha

        coeffs = Coefficients(
            b0 = b0 / a0,
            b1 = b1 / a0,
            b2 = b2 / a0,
            a1 = a1 / a0,
            a2 = a2 / a0,
            isBypass = false
        )
    }

    fun configureLowPass(sampleRate: Double, freqHz: Double, q: Double) {
        val clampedFreq = freqHz.coerceIn(20.0, sampleRate * 0.48)
        val clampedQ = q.coerceIn(0.3, 10.0)
        val omega = 2.0 * PI * clampedFreq / sampleRate
        val sinOmega = sin(omega)
        val cosOmega = cos(omega)
        val alpha = sinOmega / (2.0 * clampedQ)

        val b0 = (1.0 - cosOmega) / 2.0
        val b1 = 1.0 - cosOmega
        val b2 = (1.0 - cosOmega) / 2.0
        val a0 = 1.0 + alpha
        val a1 = -2.0 * cosOmega
        val a2 = 1.0 - alpha

        coeffs = Coefficients(
            b0 = b0 / a0,
            b1 = b1 / a0,
            b2 = b2 / a0,
            a1 = a1 / a0,
            a2 = a2 / a0,
            isBypass = false
        )
    }

    fun resetState() {
        z1 = 0.0
        z2 = 0.0
    }

    fun processSample(input: Double): Double {
        val c = coeffs
        if (c.isBypass) {
            return input
        }
        val output = c.b0 * input + z1
        z1 = c.b1 * input - c.a1 * output + z2
        z2 = c.b2 * input - c.a2 * output
        return output
    }

    fun magnitudeResponseDb(freqHz: Double, sampleRate: Double): Double {
        val c = coeffs
        if (c.isBypass) return 0.0
        val omega = 2.0 * PI * freqHz.coerceIn(10.0, sampleRate * 0.49) / sampleRate
        val cos1 = cos(omega)
        val sin1 = sin(omega)
        val cos2 = cos(2.0 * omega)
        val sin2 = sin(2.0 * omega)

        val numRe = c.b0 + c.b1 * cos1 + c.b2 * cos2
        val numIm = -(c.b1 * sin1 + c.b2 * sin2)
        val denRe = 1.0 + c.a1 * cos1 + c.a2 * cos2
        val denIm = -(c.a1 * sin1 + c.a2 * sin2)

        val numSq = numRe * numRe + numIm * numIm
        val denSq = max(denRe * denRe + denIm * denIm, 1e-18)
        return 10.0 * log10(max(numSq / denSq, 1e-12))
    }
}
