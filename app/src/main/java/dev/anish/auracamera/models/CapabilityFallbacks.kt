/*
 * SPDX-FileCopyrightText: Aura Camera contributors
 * SPDX-License-Identifier: Apache-2.0
 */

package dev.anish.auracamera.models

/**
 * Pure fallback rules for capability-dependent capture settings.
 *
 * The camera bind path used to `require()` that the persisted configuration was
 * valid for the current camera. It often is not: settings outlive the camera they
 * were chosen on, so a RAW preference that is legal on the back camera is illegal
 * on the front one, and a device that reports a quality without a given frame rate
 * is legal hardware, not a bug. Throwing there crashes the app; silently ignoring
 * it leaves the UI describing a mode the camera is not in.
 *
 * These functions answer "what should we actually use?" for a requested value and
 * the set of values the camera reports. They are deliberately pure and free of
 * Android framework types so the rules are unit-testable without a device.
 */
internal object CapabilityFallbacks {

    /**
     * Least surprising order when the requested still format is unavailable.
     * JPEG first because every camera supports it and it needs no extra pipeline.
     */
    private val PHOTO_FORMAT_PREFERENCE = listOf(
        PhotoOutputFormat.JPEG,
        PhotoOutputFormat.JPEG_ULTRA_HDR,
        PhotoOutputFormat.RAW_JPEG,
        PhotoOutputFormat.RAW,
    )

    /**
     * The requested still format when the camera supports it, otherwise the most
     * conservative supported one. Never returns an unsupported format while the
     * camera reports at least one.
     */
    fun photoOutputFormat(
        requested: PhotoOutputFormat,
        supported: Set<PhotoOutputFormat>,
    ): PhotoOutputFormat {
        if (requested in supported) return requested
        return PHOTO_FORMAT_PREFERENCE.firstOrNull { it in supported }
            ?: supported.firstOrNull()
            ?: PhotoOutputFormat.JPEG
    }

    /**
     * The requested value when supported, otherwise the best supported value at or
     * below it in [preferenceOrder] (which must run best to worst), otherwise the
     * worst supported value still available. Null only when nothing is supported.
     *
     * Stepping down rather than up is deliberate: a camera that cannot do 4K should
     * record at 1080p rather than be asked for something larger, and an exposure
     * budget that cannot do 60 fps should fall to 30, not jump to 120.
     */
    fun <T> preferredAtOrBelow(
        requested: T,
        supported: Set<T>,
        preferenceOrder: List<T>,
    ): T? {
        if (supported.isEmpty()) return null
        if (requested in supported) return requested

        val requestedIndex = preferenceOrder.indexOf(requested)
        if (requestedIndex >= 0) {
            preferenceOrder.drop(requestedIndex)
                .firstOrNull { it in supported }
                ?.let { return it }
        }
        return preferenceOrder.lastOrNull { it in supported } ?: supported.first()
    }

    /**
     * The nearest supported frame rate. Picking a rate above the request would
     * change the exposure budget more than picking one below, so ties go low.
     */
    fun frameRate(requested: Int, supported: Set<Int>): Int? {
        if (supported.isEmpty()) return null
        if (requested in supported) return requested
        return supported.sortedWith(compareBy({ kotlin.math.abs(it - requested) }, { it })).first()
    }

    /**
     * The requested extension when the camera implements it, otherwise [none].
     * A missing extension is a capability gap, not an error: the app has to stay
     * usable on the AOSP emulator and on cameras without vendor extensions.
     */
    fun extensionMode(
        requested: Int,
        supported: Set<Int>,
        none: Int,
    ): Int = if (requested == none || requested in supported) requested else none
}
