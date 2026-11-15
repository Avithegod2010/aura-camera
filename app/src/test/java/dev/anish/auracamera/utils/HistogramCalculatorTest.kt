/*
 * SPDX-FileCopyrightText: Aura Camera contributors
 * SPDX-License-Identifier: Apache-2.0
 */

package dev.anish.auracamera.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HistogramCalculatorTest {
    @Test
    fun blackPixelsLandInTheFirstBin() {
        val histogram = HistogramCalculator.calculate(intArrayOf(0xFF000000.toInt()))

        assertEquals(1, histogram[0])
        assertEquals(1, histogram.sum())
    }

    @Test
    fun whitePixelsLandInTheLastBin() {
        val histogram = HistogramCalculator.calculate(intArrayOf(0xFFFFFFFF.toInt()))

        assertEquals(1, histogram[HistogramCalculator.BIN_COUNT - 1])
        assertEquals(1, histogram.sum())
    }

    @Test
    fun midGreyLandsInTheMiddleBin() {
        val histogram = HistogramCalculator.calculate(intArrayOf(0xFF808080.toInt()))

        assertEquals(1, histogram[HistogramCalculator.BIN_COUNT / 2])
    }

    @Test
    fun emptyInputIsAllZeroes() {
        val histogram = HistogramCalculator.calculate(IntArray(0))

        assertEquals(HistogramCalculator.BIN_COUNT, histogram.size)
        assertTrue(histogram.all { it == 0 })
    }

    @Test
    fun everyPixelIsCountedExactlyOnce() {
        val pixels = IntArray(1_000) { index ->
            when (index % 3) {
                0 -> 0xFF000000.toInt()
                1 -> 0xFF808080.toInt()
                else -> 0xFFFFFFFF.toInt()
            }
        }

        val histogram = HistogramCalculator.calculate(pixels)

        assertEquals(pixels.size, histogram.sum())
    }
}
