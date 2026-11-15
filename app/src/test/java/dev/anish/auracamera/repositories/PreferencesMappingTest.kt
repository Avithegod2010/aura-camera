/*
 * SPDX-FileCopyrightText: Aura Camera contributors
 * SPDX-License-Identifier: Apache-2.0
 */

package dev.anish.auracamera.repositories

import dev.anish.auracamera.models.GestureAction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PreferencesMappingTest {
    @Test
    fun gestureActionsRoundTrip() = with(PreferencesRepository.Companion) {
        GestureAction.entries.forEach { action ->
            assertEquals(action, preferenceStringToGestureAction(action.toPreferenceString()))
        }
    }

    @Test
    fun legacyVolumeStringMapsToDefault() = with(PreferencesRepository.Companion) {
        assertEquals(GestureAction.DEFAULT, preferenceStringToGestureAction("volume"))
        assertEquals(GestureAction.DEFAULT, preferenceStringToGestureAction("default"))
    }

    @Test
    fun unknownGestureStringIsRejected() = with(PreferencesRepository.Companion) {
        assertNull(preferenceStringToGestureAction("bogus"))
        assertNull(preferenceStringToGestureAction(null))
    }
}
