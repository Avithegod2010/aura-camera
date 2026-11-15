/*
 * SPDX-FileCopyrightText: Aura Camera contributors
 * SPDX-License-Identifier: Apache-2.0
 */

package dev.anish.auracamera.utils

import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.concurrent.TimeUnit

class TimeUtilsTest {
    @Test
    fun zeroIsZero() {
        assertEquals("00:00:00", TimeUtils.convertNanosToString(0L))
    }

    @Test
    fun formatsMinutesAndSeconds() {
        assertEquals(
            "00:01:01",
            TimeUtils.convertNanosToString(TimeUnit.SECONDS.toNanos(61)),
        )
    }

    @Test
    fun formatsHoursMinutesAndSeconds() {
        val nanos = TimeUnit.HOURS.toNanos(1) +
                TimeUnit.MINUTES.toNanos(2) +
                TimeUnit.SECONDS.toNanos(3)

        assertEquals("01:02:03", TimeUtils.convertNanosToString(nanos))
    }

    @Test
    fun truncatesPartialSeconds() {
        assertEquals(
            "00:00:59",
            TimeUtils.convertNanosToString(TimeUnit.MILLISECONDS.toNanos(59_999)),
        )
    }
}
