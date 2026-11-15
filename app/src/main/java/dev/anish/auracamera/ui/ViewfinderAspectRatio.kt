/*
 * SPDX-FileCopyrightText: Aura Camera contributors
 * SPDX-License-Identifier: Apache-2.0
 */

package dev.anish.auracamera.ui

import androidx.camera.core.AspectRatio
import dev.anish.auracamera.models.CameraMode

/**
 * Aspect ratio used by the viewfinder and the CameraX use-case viewport.
 *
 * Keeping the preview box and the ImageCapture viewport on the same ratio is
 * what makes a 4:3 still actually capture 4:3 instead of being cropped to the
 * old full-bleed viewport.
 */
data class ViewfinderAspect(
    val width: Int,
    val height: Int,
    val layoutRatio: String,
)

object ViewfinderAspectRatioResolver {
    fun resolve(cameraMode: CameraMode, photoAspectRatio: Int): ViewfinderAspect = when {
        cameraMode == CameraMode.VIDEO -> ViewfinderAspect(9, 16, "9:16")
        photoAspectRatio == AspectRatio.RATIO_16_9 -> ViewfinderAspect(9, 16, "9:16")
        else -> ViewfinderAspect(3, 4, "3:4")
    }
}
