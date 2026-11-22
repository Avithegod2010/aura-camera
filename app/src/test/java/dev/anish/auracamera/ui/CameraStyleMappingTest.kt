/*
 * SPDX-FileCopyrightText: Aura Camera contributors
 * SPDX-License-Identifier: Apache-2.0
 */

package dev.anish.auracamera.ui

import androidx.camera.extensions.ExtensionMode
import dev.anish.auracamera.models.CameraMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The carousel style is the only thing the UI knows about; the capture code only
 * knows [CameraMode]. This mapping is what connects them, and it is where the
 * Night -> Photo bug lived: both styles are CameraMode.PHOTO and differ only by
 * extension mode, so anything that compares modes instead of styles cannot tell
 * them apart.
 */
class CameraStyleMappingTest {

    @Test
    fun `photo style captures stills with no extension`() {
        assertEquals(CameraMode.PHOTO, CameraStyle.PHOTO.cameraMode)
        assertEquals(ExtensionMode.NONE, CameraStyle.PHOTO.extensionMode)
    }

    @Test
    fun `video style is the only style with no extension mode`() {
        assertEquals(CameraMode.VIDEO, CameraStyle.VIDEO.cameraMode)
        assertNull(CameraStyle.VIDEO.extensionMode)
        assertEquals(CameraMode.QR, CameraStyle.SCAN.cameraMode)
        assertNull(CameraStyle.SCAN.extensionMode)
    }

    @Test
    fun `portrait and night are still captures that differ only by extension`() {
        assertEquals(CameraMode.PHOTO, CameraStyle.PORTRAIT.cameraMode)
        assertEquals(ExtensionMode.BOKEH, CameraStyle.PORTRAIT.extensionMode)

        assertEquals(CameraMode.PHOTO, CameraStyle.NIGHT.cameraMode)
        assertEquals(ExtensionMode.NIGHT, CameraStyle.NIGHT.extensionMode)
    }

    /**
     * Guards the regression: if NIGHT ever shared PHOTO's extension mode, tapping
     * Photo could not clear the effect, and the carousel would look stuck on Night.
     */
    @Test
    fun `every still-capturing style has a distinct extension mode`() {
        // NONE is a real extension value (PHOTO uses it to clear any effect), so
        // "has an extension" is not the same as "applies an effect".
        val effectStyles = CameraStyle.entries.filter {
            it.cameraMode == CameraMode.PHOTO &&
                it.extensionMode != null &&
                it.extensionMode != ExtensionMode.NONE
        }
        val extensionModes = effectStyles.map { it.extensionMode }
        assertEquals(
            "still-capturing styles must not share an extension mode",
            extensionModes.size,
            extensionModes.toSet().size,
        )
        assertTrue(
            "at least the Portrait and Night effects are expected",
            extensionModes.containsAll(listOf(ExtensionMode.BOKEH, ExtensionMode.NIGHT)),
        )
    }

    @Test
    fun `every style has a label`() {
        CameraStyle.entries.forEach { style ->
            assertNotNull("style $style has no label resource", style.labelRes)
        }
    }
}
