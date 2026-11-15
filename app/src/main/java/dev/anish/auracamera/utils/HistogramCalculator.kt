/*
 * SPDX-FileCopyrightText: Aura Camera contributors
 * SPDX-License-Identifier: Apache-2.0
 */

package dev.anish.auracamera.utils

/**
 * Builds a compact luminance histogram from ARGB preview pixels.
 *
 * The preview copy is intentionally small (96x96 in the Pro sheet), so this
 * runs on a background dispatcher and never blocks the camera surface.
 */
object HistogramCalculator {
    const val BIN_COUNT = 64

    fun calculate(pixels: IntArray): IntArray {
        val histogram = IntArray(BIN_COUNT)
        for (pixel in pixels) {
            val red = (pixel shr 16) and 0xFF
            val green = (pixel shr 8) and 0xFF
            val blue = pixel and 0xFF

            // Rec. 709 luma weights scaled to 8 bits (54 + 183 + 19 = 256).
            val luma = (red * 54 + green * 183 + blue * 19) shr 8
            val bin = (luma * BIN_COUNT / 256).coerceIn(0, BIN_COUNT - 1)
            histogram[bin]++
        }
        return histogram
    }
}
