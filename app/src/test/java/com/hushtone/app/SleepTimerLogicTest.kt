package com.hushtone.app

import com.hushtone.app.model.SLEEP_TIMER_MAX_MS
import com.hushtone.app.model.SLEEP_TIMER_PRESET_15M_MS
import com.hushtone.app.model.SLEEP_TIMER_PRESET_1H_MS
import com.hushtone.app.model.SLEEP_TIMER_PRESET_2H_MS
import com.hushtone.app.model.SLEEP_TIMER_PRESET_30M_MS
import com.hushtone.app.model.SLEEP_TIMER_SLIDER_STOPS_MS
import com.hushtone.app.model.buildSleepTimerCountdownScaleLabels
import com.hushtone.app.model.formatCompactSleepTimerDuration
import com.hushtone.app.model.formatSleepTimerScaleMark
import com.hushtone.app.model.matchingSleepTimerPresetMs
import com.hushtone.app.model.sleepTimerDurationToFraction
import com.hushtone.app.model.sleepTimerFractionToStopIndex
import com.hushtone.app.model.sleepTimerNextStopMs
import com.hushtone.app.model.sleepTimerPrevStopMs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SleepTimerLogicTest {

    @Test
    fun formatCompactDuration_handlesOffAndUnitsCorrectly() {
        assertEquals("Off", formatCompactSleepTimerDuration(0L))
        assertEquals("Off", formatCompactSleepTimerDuration(-500L))
        assertEquals("45s", formatCompactSleepTimerDuration(45_000L))
        assertEquals("5s", formatCompactSleepTimerDuration(5_000L))
        assertEquals("15m 00s", formatCompactSleepTimerDuration(SLEEP_TIMER_PRESET_15M_MS))
        assertEquals("14m 59s", formatCompactSleepTimerDuration(14L * 60_000L + 59_000L))
        assertEquals("59m 00s", formatCompactSleepTimerDuration(59L * 60_000L))
        assertEquals("59m 59s", formatCompactSleepTimerDuration(59L * 60_000L + 59_000L))
        assertEquals("1h 00m 00s", formatCompactSleepTimerDuration(SLEEP_TIMER_PRESET_1H_MS))
        assertEquals("1h 00m 05s", formatCompactSleepTimerDuration(3_605_000L))
        assertEquals("2h 00m 00s", formatCompactSleepTimerDuration(SLEEP_TIMER_PRESET_2H_MS))
        assertEquals("10h 25m 00s", formatCompactSleepTimerDuration((10L * 60L + 25L) * 60_000L))
        assertEquals(
            "10h 25m 30s",
            formatCompactSleepTimerDuration((10L * 3_600L + 25L * 60L + 30L) * 1_000L)
        )
        assertEquals("2h 00m 05s", formatCompactSleepTimerDuration((2L * 3_600L + 5L) * 1_000L))
        assertEquals("12h 00m 00s", formatCompactSleepTimerDuration(SLEEP_TIMER_MAX_MS))
    }

    @Test
    fun matchingPreset_matchesOnlyConfiguredQuickPresets() {
        assertEquals(SLEEP_TIMER_PRESET_15M_MS, matchingSleepTimerPresetMs(15L * 60_000L))
        assertEquals(SLEEP_TIMER_PRESET_30M_MS, matchingSleepTimerPresetMs(30L * 60_000L))
        assertEquals(SLEEP_TIMER_PRESET_1H_MS, matchingSleepTimerPresetMs(60L * 60_000L))
        assertEquals(SLEEP_TIMER_PRESET_2H_MS, matchingSleepTimerPresetMs(120L * 60_000L))
        assertNull(matchingSleepTimerPresetMs(45L * 60_000L))
        assertNull(matchingSleepTimerPresetMs(0L))
    }

    @Test
    fun sliderStops_mapExactPointsAndProportionalCustomDurations() {
        assertEquals(13, SLEEP_TIMER_SLIDER_STOPS_MS.size)
        assertEquals(0f, sleepTimerDurationToFraction(0L), 0.0001f)
        assertEquals(0.25f, sleepTimerDurationToFraction(15L * 60_000L), 0.0001f)
        assertEquals(0.50f, sleepTimerDurationToFraction(60L * 60_000L), 0.0001f)
        assertEquals(0.75f, sleepTimerDurationToFraction(300L * 60_000L), 0.0001f)
        assertEquals(1f, sleepTimerDurationToFraction(SLEEP_TIMER_MAX_MS), 0.0001f)

        // 20m is 1/3 between index 3 (15m) and index 4 (30m)
        assertEquals((3f + 1f / 3f) / 12f, sleepTimerDurationToFraction(20L * 60_000L), 0.0005f)
        // 4h is halfway between index 8 (3h) and index 9 (5h)
        assertEquals(8.5f / 12f, sleepTimerDurationToFraction(240L * 60_000L), 0.0005f)

        assertEquals(0, sleepTimerFractionToStopIndex(0f))
        assertEquals(3, sleepTimerFractionToStopIndex(0.25f))
        assertEquals(6, sleepTimerFractionToStopIndex(0.50f))
        assertEquals(9, sleepTimerFractionToStopIndex(0.75f))
        assertEquals(12, sleepTimerFractionToStopIndex(1f))

        assertEquals(30L * 60_000L, sleepTimerNextStopMs(20L * 60_000L))
        assertEquals(15L * 60_000L, sleepTimerPrevStopMs(20L * 60_000L))
    }

    @Test
    fun countdownScaleLabels_computeFiveProportionalMarksCorrectly() {
        assertEquals("0", formatSleepTimerScaleMark(0L))
        assertEquals("1m15s", formatSleepTimerScaleMark(75_000L))
        assertEquals("15m", formatSleepTimerScaleMark(15L * 60_000L))
        assertEquals("1h30m", formatSleepTimerScaleMark(90L * 60_000L))
        assertEquals("12h", formatSleepTimerScaleMark(SLEEP_TIMER_MAX_MS))

        assertEquals(
            listOf(0 to "0", 3 to "15m", 6 to "30m", 9 to "45m", 12 to "1h"),
            buildSleepTimerCountdownScaleLabels(SLEEP_TIMER_PRESET_1H_MS)
        )
        assertEquals(
            listOf(0 to "0", 3 to "2m30s", 6 to "5m", 9 to "7m30s", 12 to "10m"),
            buildSleepTimerCountdownScaleLabels(10L * 60_000L)
        )
        assertEquals(
            listOf(0 to "0", 3 to "30m", 6 to "1h", 9 to "1h30m", 12 to "2h"),
            buildSleepTimerCountdownScaleLabels(SLEEP_TIMER_PRESET_2H_MS)
        )
    }
}
