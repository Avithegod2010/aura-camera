/*
 * SPDX-FileCopyrightText: Aura Camera contributors
 * SPDX-License-Identifier: Apache-2.0
 */

package dev.anish.auracamera.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PersistentPreviewSurfaceTest {
    @Test
    fun frameGateReportsOnlyTheFirstFrame() {
        val gate = PreviewFrameGate()

        assertTrue(gate.onFrame())
        assertFalse(gate.onFrame())
        assertFalse(gate.onFrame())
    }

    @Test
    fun newGateReportsTheFirstFrameAfterRebind() {
        val initialGate = PreviewFrameGate()
        assertTrue(initialGate.onFrame())
        assertFalse(initialGate.onFrame())

        val reboundGate = PreviewFrameGate()
        assertTrue(reboundGate.onFrame())
    }

    @Test
    fun attachKeyIncludesAspectRatioAndRotation() {
        val portrait = PreviewAttachKey(aspectWidth = 3, aspectHeight = 4, rotation = 0)
        val same = PreviewAttachKey(aspectWidth = 3, aspectHeight = 4, rotation = 0)
        val landscape = PreviewAttachKey(aspectWidth = 3, aspectHeight = 4, rotation = 1)
        val video = PreviewAttachKey(aspectWidth = 9, aspectHeight = 16, rotation = 0)

        assertEquals(portrait, same)
        assertNotEquals(portrait, landscape)
        assertNotEquals(portrait, video)
    }
}
