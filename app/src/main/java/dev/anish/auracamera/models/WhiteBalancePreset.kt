/*
 * SPDX-FileCopyrightText: Aura Camera contributors
 * SPDX-License-Identifier: Apache-2.0
 */

package dev.anish.auracamera.models

import android.hardware.camera2.CameraMetadata
import androidx.annotation.StringRes
import dev.anish.auracamera.R

/**
 * White balance presets exposed by the Pro panel.
 *
 * The values map directly to Camera2's CONTROL_AWB_MODE. AUTO keeps the
 * camera's own white balance; the others lock the preview and capture to the
 * selected illuminant, which is how a traditional Pro mode behaves.
 */
enum class WhiteBalancePreset(
    @StringRes val labelRes: Int,
    val camera2Mode: Int,
) {
    AUTO(
        R.string.white_balance_auto,
        CameraMetadata.CONTROL_AWB_MODE_AUTO,
    ),
    DAYLIGHT(
        R.string.white_balance_daylight,
        CameraMetadata.CONTROL_AWB_MODE_DAYLIGHT,
    ),
    CLOUDY(
        R.string.white_balance_cloudy,
        CameraMetadata.CONTROL_AWB_MODE_CLOUDY_DAYLIGHT,
    ),
    INCANDESCENT(
        R.string.white_balance_incandescent,
        CameraMetadata.CONTROL_AWB_MODE_INCANDESCENT,
    ),
    FLUORESCENT(
        R.string.white_balance_fluorescent,
        CameraMetadata.CONTROL_AWB_MODE_FLUORESCENT,
    ),
}
