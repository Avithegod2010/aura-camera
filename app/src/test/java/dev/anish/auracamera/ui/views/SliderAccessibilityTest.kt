/*
 * SPDX-FileCopyrightText: Aura Camera contributors
 * SPDX-License-Identifier: Apache-2.0
 */

package dev.anish.auracamera.ui.views

import org.junit.Assert.assertEquals
import org.junit.Test

class SliderAccessibilityTest {
    @Test
    fun stepSizeUsesConfiguredSteps() {
        assertEquals(0.1f, SliderAccessibility.stepSize(10, 0.05f), 0.0001f)
    }

    @Test
    fun stepSizeFallsBackWhenUnstepped() {
        assertEquals(0.05f, SliderAccessibility.stepSize(0, 0.05f), 0.0001f)
    }

    @Test
    fun forwardStepClampsAtOne() {
        assertEquals(1f, SliderAccessibility.adjustedProgress(0.98f, 0.05f, true), 0.0001f)
    }

    @Test
    fun backwardStepClampsAtZero() {
        assertEquals(0f, SliderAccessibility.adjustedProgress(0.02f, 0.05f, false), 0.0001f)
    }

    @Test
    fun steppedProgressMovesExactlyOneStep() {
        assertEquals(0.45f, SliderAccessibility.adjustedProgress(0.4f, 0.05f, true), 0.0001f)
        assertEquals(0.35f, SliderAccessibility.adjustedProgress(0.4f, 0.05f, false), 0.0001f)
    }
}
