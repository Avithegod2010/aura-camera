/*
 * SPDX-FileCopyrightText: The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package dev.anish.auracamera.ext

import android.view.View
import android.view.animation.AccelerateDecelerateInterpolator
import dev.anish.auracamera.models.Rotation

internal fun View.setPadding(value: Int) {
    setPadding(value, value, value, value)
}

internal fun View.smoothRotate(rotation: Float) {
    with(animate()) {
        cancel()
        rotationBy(Rotation.getDifference(this@smoothRotate.rotation, rotation))
            .interpolator = AccelerateDecelerateInterpolator()
    }
}
