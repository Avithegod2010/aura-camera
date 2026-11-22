/*
 * SPDX-FileCopyrightText: Aura Camera contributors
 * SPDX-License-Identifier: Apache-2.0
 */

package dev.anish.auracamera.models

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * These rules replace `require()` calls that crashed the app when a persisted
 * setting did not fit the current camera, so the interesting cases are the ones
 * where the request is impossible.
 *
 * No CameraX types here on purpose: loading `Quality` initialises Android framework
 * classes and throws ExceptionInInitializerError in a plain JVM test — which is what
 * the first version of this file did, and why the quality rule is exercised with an
 * integer ladder instead.
 */
class CapabilityFallbacksTest {

    /** Stand-in for the real ladder: 4K down to 480p. */
    private val qualityLadder = listOf(2160, 1440, 1080, 720, 480)

    // region still format

    @Test
    fun `requested photo format is kept when supported`() {
        val supported = setOf(PhotoOutputFormat.JPEG, PhotoOutputFormat.RAW)
        assertEquals(
            PhotoOutputFormat.RAW,
            CapabilityFallbacks.photoOutputFormat(PhotoOutputFormat.RAW, supported),
        )
    }

    @Test
    fun `unsupported raw falls back to jpeg when the camera has it`() {
        val supported = setOf(PhotoOutputFormat.JPEG, PhotoOutputFormat.JPEG_ULTRA_HDR)
        assertEquals(
            PhotoOutputFormat.JPEG,
            CapabilityFallbacks.photoOutputFormat(PhotoOutputFormat.RAW_JPEG, supported),
        )
    }

    @Test
    fun `unsupported raw falls back to whatever is supported when jpeg is absent`() {
        // RAW-only camera: the fallback must still be a format it can capture.
        assertEquals(
            PhotoOutputFormat.RAW,
            CapabilityFallbacks.photoOutputFormat(
                PhotoOutputFormat.RAW_JPEG,
                setOf(PhotoOutputFormat.RAW),
            ),
        )
    }

    @Test
    fun `no reported format still yields a usable request`() {
        assertEquals(
            PhotoOutputFormat.JPEG,
            CapabilityFallbacks.photoOutputFormat(PhotoOutputFormat.RAW, emptySet()),
        )
    }

    // region preferred at or below

    @Test
    fun `requested value is kept when supported`() {
        assertEquals(
            720,
            CapabilityFallbacks.preferredAtOrBelow(720, setOf(1080, 720), qualityLadder),
        )
    }

    @Test
    fun `unsupported value steps down to the best supported at or below it`() {
        // Asked for 4K, camera has 1080p and 720p: 1080p wins, not 720p.
        assertEquals(
            1080,
            CapabilityFallbacks.preferredAtOrBelow(2160, setOf(1080, 720), qualityLadder),
        )
    }

    @Test
    fun `when nothing at or below is supported the worst supported value is used`() {
        // Asked for 480p, camera only does 4K: 4K is the only usable answer.
        assertEquals(
            2160,
            CapabilityFallbacks.preferredAtOrBelow(480, setOf(2160), qualityLadder),
        )
    }

    @Test
    fun `a value outside the ladder falls back to the last supported entry`() {
        // Unknown request (e.g. a quality added by a newer CameraX): it matches no
        // rung, so it takes the same branch as "nothing at or below is supported".
        assertEquals(
            480,
            CapabilityFallbacks.preferredAtOrBelow(12345, setOf(1080, 720, 480), qualityLadder),
        )
    }

    @Test
    fun `nothing supported returns null rather than guessing`() {
        assertNull(CapabilityFallbacks.preferredAtOrBelow(1080, emptySet(), qualityLadder))
    }

    // region frame rate

    @Test
    fun `requested frame rate is kept when supported`() {
        assertEquals(30, CapabilityFallbacks.frameRate(30, setOf(30, 60)))
    }

    @Test
    fun `unsupported frame rate picks the nearest supported one`() {
        assertEquals(30, CapabilityFallbacks.frameRate(24, setOf(15, 30, 60)))
        assertEquals(60, CapabilityFallbacks.frameRate(50, setOf(30, 60)))
    }

    @Test
    fun `ties between frame rates go to the lower rate`() {
        // 45 is equidistant from 30 and 60; a slower rate costs less light.
        assertEquals(30, CapabilityFallbacks.frameRate(45, setOf(60, 30)))
    }

    @Test
    fun `no supported frame rate returns null rather than guessing`() {
        assertNull(CapabilityFallbacks.frameRate(30, emptySet()))
    }

    // region extension

    private val none = 0
    private val bokeh = 1
    private val night = 4

    @Test
    fun `supported extension is kept`() {
        assertEquals(night, CapabilityFallbacks.extensionMode(night, setOf(night), none))
    }

    @Test
    fun `unsupported extension falls back to none`() {
        assertEquals(none, CapabilityFallbacks.extensionMode(night, setOf(bokeh), none))
    }

    @Test
    fun `none is always allowed even when the camera reports no extensions`() {
        assertEquals(none, CapabilityFallbacks.extensionMode(none, emptySet(), none))
    }
}
