/*
 * SPDX-FileCopyrightText: Aura Camera contributors
 * SPDX-License-Identifier: Apache-2.0
 */

package dev.anish.auracamera.models

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ManualControlMathTest {
    private val isoRange = 100..3200
    private val exposureRange = 1_000_000L..1_000_000_000L

    @Test
    fun isoEndpointsAndMidpointAreMonotonic() {
        assertEquals(100, ManualControlMath.isoForProgress(0f, isoRange))
        assertEquals(3200, ManualControlMath.isoForProgress(1f, isoRange))

        val midpoint = ManualControlMath.isoForProgress(0.5f, isoRange)
        assertTrue(midpoint in isoRange)
        assertTrue(midpoint > 100)
        assertTrue(midpoint < 3200)
        assertEquals(
            0.5f,
            ManualControlMath.progressForIso(midpoint, isoRange),
            0.01f,
        )
    }

    @Test
    fun exposureEndpointsAndMidpointAreMonotonic() {
        assertEquals(1_000_000L, ManualControlMath.exposureTimeForProgress(0f, exposureRange))
        assertEquals(1_000_000_000L, ManualControlMath.exposureTimeForProgress(1f, exposureRange))

        val midpoint = ManualControlMath.exposureTimeForProgress(0.5f, exposureRange)
        assertTrue(midpoint in exposureRange)
        assertEquals(
            0.5f,
            ManualControlMath.progressForExposureTime(midpoint, exposureRange),
            0.01f,
        )
    }

    @Test
    fun progressIsClamped() {
        assertEquals(0f, ManualControlMath.progressForIso(1, isoRange), 0f)
        assertEquals(1f, ManualControlMath.progressForIso(99_999, isoRange), 0f)
        assertEquals(0f, ManualControlMath.progressForExposureTime(1, exposureRange), 0f)
        assertEquals(1f, ManualControlMath.progressForExposureTime(Long.MAX_VALUE, exposureRange), 0f)
    }

    @Test
    fun exposureTimeFormattingUsesFractionsAndSeconds() {
        assertEquals("1/60 s", ManualControlMath.formatExposureTime(16_666_667L))
        assertEquals("1/1000 s", ManualControlMath.formatExposureTime(1_000_000L))
        assertEquals("1/2 s", ManualControlMath.formatExposureTime(500_000_000L))
        assertEquals("1.0 s", ManualControlMath.formatExposureTime(1_000_000_000L))
    }

    @Test
    fun focusFormattingUsesDiopters() {
        assertEquals("∞", ManualControlMath.formatFocusDistance(0f))
        assertEquals("0.50 m", ManualControlMath.formatFocusDistance(2f))
        assertEquals("1.00 m", ManualControlMath.formatFocusDistance(1f))
    }

    @Test
    fun normalizationClampsAndDisablesUnsupportedControls() {
        val state = ManualControlState(
            exposureEnabled = true,
            iso = 50,
            exposureTimeNanos = 10L,
            focusEnabled = true,
            focusDistanceDiopters = 20f,
        )
        val ranges = ManualControlRanges(
            iso = isoRange,
            exposureTimeNanos = exposureRange,
            minimumFocusDistance = 10f,
        )

        val normalized = state.normalized(ranges)
        assertEquals(100, normalized.iso)
        assertEquals(1_000_000L, normalized.exposureTimeNanos)
        assertEquals(10f, normalized.focusDistanceDiopters, 0f)
        assertTrue(normalized.exposureEnabled)
        assertTrue(normalized.focusEnabled)

        val unsupported = state.normalized(ManualControlRanges())
        assertFalse(unsupported.exposureEnabled)
        assertFalse(unsupported.focusEnabled)
    }
}
