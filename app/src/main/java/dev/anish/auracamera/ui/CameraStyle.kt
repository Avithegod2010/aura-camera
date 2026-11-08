/*
 * SPDX-FileCopyrightText: Aura Camera contributors
 * SPDX-License-Identifier: Apache-2.0
 */

package dev.anish.auracamera.ui

import androidx.annotation.StringRes
import androidx.camera.extensions.ExtensionMode
import dev.anish.auracamera.R
import dev.anish.auracamera.models.CameraMode

/**
 * What the user sees in the bottom mode carousel.
 *
 * Several styles share the same underlying [CameraMode] but select a different
 * CameraX vendor extension. Keeping this separate from [CameraMode] means the
 * capture code keeps its simple Photo/Video/QR state machine.
 */
enum class CameraStyle(
    val cameraMode: CameraMode,
    @ExtensionMode.Mode val extensionMode: Int?,
    @StringRes val labelRes: Int,
) {
    PHOTO(
        CameraMode.PHOTO,
        ExtensionMode.NONE,
        R.string.camera_mode_photo,
    ),
    VIDEO(
        CameraMode.VIDEO,
        null,
        R.string.camera_mode_video,
    ),
    PORTRAIT(
        CameraMode.PHOTO,
        ExtensionMode.BOKEH,
        R.string.camera_style_portrait,
    ),
    NIGHT(
        CameraMode.PHOTO,
        ExtensionMode.NIGHT,
        R.string.camera_style_night,
    ),
    SCAN(
        CameraMode.QR,
        null,
        R.string.camera_mode_qr,
    ),
}
