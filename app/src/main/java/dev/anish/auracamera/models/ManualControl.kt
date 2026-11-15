/*
 * SPDX-FileCopyrightText: Aura Camera contributors
 * SPDX-License-Identifier: Apache-2.0
 */

package dev.anish.auracamera.models

import java.util.Locale
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.roundToLong

/**
 * Manual exposure and focus state for the Pro panel.
 *
 * A null/disabled field means the corresponding Camera2 control is left alone,
 * so CameraX keeps its auto exposure, flash and tap-to-focus behaviour.
 */
data class ManualControlState(
    val exposureEnabled: Boolean = false,
    val iso: Int = DEFAULT_ISO,
    val exposureTimeNanos: Long = DEFAULT_EXPOSURE_TIME_NANOS,
    val focusEnabled: Boolean = false,
    val focusDistanceDiopters: Float = 0f,
) {
    companion object {
        const val DEFAULT_ISO = 400
        const val DEFAULT_EXPOSURE_TIME_NANOS = 16_666_667L // 1/60 s

        val DEFAULT = ManualControlState()
    }
}

/**
 * Hardware ranges used by the manual controls. Any null range means the camera
 * does not support that control.
 */
data class ManualControlRanges(
    val iso: IntRange? = null,
    val exposureTimeNanos: LongRange? = null,
    val minimumFocusDistance: Float? = null,
) {
    val supportsExposure: Boolean
        get() {
            val isoRange = iso ?: return false
            val exposureTimeRange = exposureTimeNanos ?: return false
            return isoRange.first > 0 &&
                    isoRange.last > isoRange.first &&
                    exposureTimeRange.first > 0 &&
                    exposureTimeRange.last > exposureTimeRange.first
        }

    val supportsFocus: Boolean
        get() = minimumFocusDistance != null && minimumFocusDistance > 0f
}

/**
 * Pure mapping and formatting helpers for the manual Pro controls.
 *
 * ISO and shutter are mapped logarithmically so the sliders spend roughly the
 * same travel on each stop. Focus is linear in diopters, matching Camera2's
 * LENS_FOCUS_DISTANCE.
 */
object ManualControlMath {
    fun clampProgress(progress: Float): Float = progress.coerceIn(0f, 1f)

    fun isoForProgress(progress: Float, range: IntRange): Int {
        if (range.first <= 0 || range.last <= range.first) {
            return range.first
        }

        val min = range.first.toDouble()
        val max = range.last.toDouble()
        return (min * (max / min).pow(clampProgress(progress).toDouble()))
            .roundToInt()
            .coerceIn(range)
    }

    fun progressForIso(iso: Int, range: IntRange): Float {
        if (range.first <= 0 || range.last <= range.first) {
            return 0f
        }
        if (iso <= range.first) {
            return 0f
        }
        if (iso >= range.last) {
            return 1f
        }

        val min = range.first.toDouble()
        val max = range.last.toDouble()
        return (ln(iso / min) / ln(max / min)).toFloat().coerceIn(0f, 1f)
    }

    fun exposureTimeForProgress(progress: Float, range: LongRange): Long {
        if (range.first <= 0 || range.last <= range.first) {
            return range.first
        }

        val min = range.first.toDouble()
        val max = range.last.toDouble()
        return (min * (max / min).pow(clampProgress(progress).toDouble()))
            .roundToLong()
            .coerceIn(range)
    }

    fun progressForExposureTime(nanos: Long, range: LongRange): Float {
        if (range.first <= 0 || range.last <= range.first) {
            return 0f
        }
        if (nanos <= range.first) {
            return 0f
        }
        if (nanos >= range.last) {
            return 1f
        }

        val min = range.first.toDouble()
        val max = range.last.toDouble()
        return (ln(nanos / min) / ln(max / min)).toFloat().coerceIn(0f, 1f)
    }

    fun focusDistanceForProgress(progress: Float, minimumFocusDistance: Float): Float =
        clampProgress(progress) * minimumFocusDistance

    fun progressForFocusDistance(distance: Float, minimumFocusDistance: Float): Float {
        if (minimumFocusDistance <= 0f) {
            return 0f
        }
        return (distance / minimumFocusDistance).coerceIn(0f, 1f)
    }

    fun formatIso(iso: Int): String = iso.toString()

    fun formatExposureTime(nanos: Long): String {
        if (nanos <= 0) {
            return "—"
        }
        if (nanos >= NANOS_PER_SECOND) {
            return String.format(Locale.US, "%.1f s", nanos / NANOS_PER_SECOND.toDouble())
        }

        val denominator = (NANOS_PER_SECOND.toDouble() / nanos)
            .roundToLong()
            .coerceAtLeast(1)
        return "1/$denominator s"
    }

    fun formatFocusDistance(diopters: Float): String {
        if (diopters <= 0.01f) {
            return "∞"
        }

        val meters = 1f / diopters
        return if (meters >= 10f) {
            "∞"
        } else {
            String.format(Locale.US, "%.2f m", meters)
        }
    }

    private const val NANOS_PER_SECOND = 1_000_000_000L
}

/**
 * Clamp a persisted or restored state to the current camera's ranges.
 */
fun ManualControlState.normalized(ranges: ManualControlRanges): ManualControlState = copy(
    exposureEnabled = exposureEnabled && ranges.supportsExposure,
    iso = ranges.iso?.let { iso.coerceIn(it) } ?: iso,
    exposureTimeNanos = ranges.exposureTimeNanos?.let {
        exposureTimeNanos.coerceIn(it)
    } ?: exposureTimeNanos,
    focusEnabled = focusEnabled && ranges.supportsFocus,
    focusDistanceDiopters = ranges.minimumFocusDistance?.let {
        focusDistanceDiopters.coerceIn(0f, it)
    } ?: focusDistanceDiopters,
)
