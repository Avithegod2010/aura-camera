/*
 * SPDX-FileCopyrightText: Aura Camera contributors
 * SPDX-License-Identifier: Apache-2.0
 */

package dev.anish.auracamera.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PixelLookToneTest {
    @Test
    fun lutHas256MonotonicEntries() {
        val lut = PixelLookProcessor.buildLut(redGain = 1f)

        assertEquals(256, lut.size)
        for (index in 1 until lut.size) {
            assertTrue(
                "LUT must not reverse at $index: ${lut[index - 1]} -> ${lut[index]}",
                lut[index] >= lut[index - 1],
            )
        }
    }

    @Test
    fun lutLiftsShadowsAndRollsOffHighlights() {
        val lut = PixelLookProcessor.buildLut(redGain = 1f)

        assertTrue("Black should be lifted, was ${lut[0]}", lut[0] in 1..12)
        assertTrue("White should be rolled off, was ${lut[255]}", lut[255] < 255)
    }

    @Test
    fun channelGainsSeparateWarmAndCoolChannels() {
        val red = PixelLookProcessor.buildLut(redGain = 1.018f)
        val blue = PixelLookProcessor.buildLut(redGain = 0.984f)

        assertTrue(
            "Warm red channel should be above the cool blue channel at mid-grey",
            red[128] > blue[128],
        )
    }
}
