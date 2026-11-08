/*
 * SPDX-FileCopyrightText: Aura Camera contributors
 * SPDX-License-Identifier: Apache-2.0
 */

package dev.anish.auracamera.utils

import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View

/**
 * Small, consistent haptic vocabulary for the camera.
 *
 * The camera is a high-frequency, one-handed app: every primary control should
 * acknowledge the touch without buzzing like a notification. We deliberately
 * use the platform's haptic feedback constants so the user's system haptic
 * settings are respected.
 */
object Haptics {
    /** Whether haptic feedback is enabled by the user. */
    @Volatile
    var enabled: Boolean = true

    /** Light tick for mode switches, lens changes and discrete toggles. */
    fun tick(view: View) {
        if (!enabled) return
        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
    }

    /** Crisp confirmation for the shutter. */
    fun shutter(view: View) {
        if (!enabled) return
        view.performHapticFeedback(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                HapticFeedbackConstants.CONFIRM
            } else {
                HapticFeedbackConstants.VIRTUAL_KEY
            }
        )
    }

    /** Toggle feedback for flash, timer, grid and similar controls. */
    fun toggle(view: View, enabled: Boolean) {
        if (!Haptics.enabled) return
        view.performHapticFeedback(
            if (enabled) {
                HapticFeedbackConstants.TOGGLE_ON
            } else {
                HapticFeedbackConstants.TOGGLE_OFF
            }
        )
    }

    /** Long-press feedback, e.g. the flash long-press for torch. */
    fun longPress(view: View) {
        if (!enabled) return
        view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
    }
}
