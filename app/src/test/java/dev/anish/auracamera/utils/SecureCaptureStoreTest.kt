/*
 * SPDX-FileCopyrightText: Aura Camera contributors
 * SPDX-License-Identifier: Apache-2.0
 */

package dev.anish.auracamera.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.File
import java.nio.file.Files

class SecureCaptureStoreTest {
    @Test
    fun fileNameRoundTripsThroughTimestampOf() {
        val timestamp = 1_700_000_000_123L

        assertEquals(timestamp, SecureCaptureStore.timestampOf(SecureCaptureStore.fileName(timestamp)))
    }

    @Test
    fun timestampOfRejectsNamesItDidNotWrite() {
        assertNull(SecureCaptureStore.timestampOf("aura_1700000000000.jpg"))
        assertNull(SecureCaptureStore.timestampOf("secure_.jpg"))
        assertNull(SecureCaptureStore.timestampOf("secure_12x3.jpg"))
        assertNull(SecureCaptureStore.timestampOf("secure_1700000000000.png"))
        assertNull(SecureCaptureStore.timestampOf("secure_1700000000000.jpg.tmp"))
    }

    @Test
    fun pendingFilesSkipsEmptyAndForeignFilesAndOrdersOldestFirst() {
        val directory = Files.createTempDirectory("secure-captures").toFile()

        try {
            File(directory, SecureCaptureStore.fileName(300L)).writeText("newest")
            File(directory, SecureCaptureStore.fileName(100L)).writeText("oldest")
            File(directory, SecureCaptureStore.fileName(200L)).writeText("middle")
            // A capture that was interrupted before any byte landed must not be published.
            File(directory, SecureCaptureStore.fileName(400L)).createNewFile()
            File(directory, "aura_500.jpg").writeText("not ours")

            val names = SecureCaptureStore.pendingFiles(directory).map { it.name }

            assertEquals(
                listOf(
                    SecureCaptureStore.fileName(100L),
                    SecureCaptureStore.fileName(200L),
                    SecureCaptureStore.fileName(300L),
                ),
                names,
            )
        } finally {
            directory.deleteRecursively()
        }
    }

    @Test
    fun pendingFilesIsEmptyWhenNothingWasCaptured() {
        val missing = File(
            System.getProperty("java.io.tmpdir"),
            "secure-captures-missing-${System.nanoTime()}",
        )

        assertEquals(emptyList<File>(), SecureCaptureStore.pendingFiles(missing))
    }
}
