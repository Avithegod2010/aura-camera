/*
 * SPDX-FileCopyrightText: Aura Camera contributors
 * SPDX-License-Identifier: Apache-2.0
 */

package dev.anish.auracamera.ui

import androidx.camera.core.AspectRatio
import dev.anish.auracamera.models.CameraMode
import org.junit.Assert.assertEquals
import org.junit.Test

class ViewfinderAspectRatioResolverTest {
    @Test
    fun photo43UsesPortrait3x4() {
        assertEquals(
            ViewfinderAspect(3, 4, "3:4"),
            ViewfinderAspectRatioResolver.resolve(
                CameraMode.PHOTO,
                AspectRatio.RATIO_4_3,
            ),
        )
    }

    @Test
    fun photo169UsesPortrait9x16() {
        assertEquals(
            ViewfinderAspect(9, 16, "9:16"),
            ViewfinderAspectRatioResolver.resolve(
                CameraMode.PHOTO,
                AspectRatio.RATIO_16_9,
            ),
        )
    }

    @Test
    fun videoAlwaysUses16x9EvenWhenPhotoIs43() {
        assertEquals(
            ViewfinderAspect(9, 16, "9:16"),
            ViewfinderAspectRatioResolver.resolve(
                CameraMode.VIDEO,
                AspectRatio.RATIO_4_3,
            ),
        )
    }

    @Test
    fun qrFollowsPhotoRatio() {
        assertEquals(
            ViewfinderAspect(3, 4, "3:4"),
            ViewfinderAspectRatioResolver.resolve(
                CameraMode.QR,
                AspectRatio.RATIO_4_3,
            ),
        )
    }
}
