/*
 * SPDX-FileCopyrightText: Aura Camera contributors
 * SPDX-License-Identifier: Apache-2.0
 */

package dev.anish.auracamera.ext

import org.junit.Assert.assertEquals
import org.junit.Test

class MapToRangeTest {
    @Test
    fun mapsEndpoints() {
        assertEquals(0, Int.mapToRange(0..10, 0f))
        assertEquals(10, Int.mapToRange(0..10, 1f))
    }

    @Test
    fun mapsMidpoint() {
        assertEquals(5, Int.mapToRange(0..10, 0.5f))
    }

    @Test
    fun mapsCustomRange() {
        assertEquals(15, Int.mapToRange(10..20, 0.5f))
        assertEquals(20, Int.mapToRange(10..20, 1f))
    }
}
