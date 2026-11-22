/*
 * SPDX-FileCopyrightText: Aura Camera contributors
 * SPDX-License-Identifier: Apache-2.0
 */

package dev.anish.auracamera.utils

import android.content.Context
import android.net.Uri
import android.util.Log
import java.io.File

/**
 * App-private holding area for photos taken while the device is locked.
 *
 * A capture from a lock-screen session must not reach the shared MediaStore before the
 * user has actually unlocked the phone: DCIM/Camera is readable by every app holding
 * READ_MEDIA_IMAGES, so a pre-unlock photo would be exposed there and would also show up
 * in the normal camera roll. Files live in `filesDir`, which MediaStore does not index and
 * other apps cannot read, and they are copied into DCIM/Camera by [publishPending] once the
 * keyguard has been dismissed.
 */
object SecureCaptureStore {
    private const val TAG = "SecureCaptureStore"

    private const val DIRECTORY_NAME = "secure-captures"
    private const val FILENAME_PREFIX = "secure_"
    private const val FILENAME_SUFFIX = ".jpg"
    private const val MIME_TYPE = "image/jpeg"

    /** Name of the private file holding the photo taken at [timestamp], in milliseconds. */
    fun fileName(timestamp: Long): String = "$FILENAME_PREFIX$timestamp$FILENAME_SUFFIX"

    /**
     * Capture timestamp encoded in a file name, or null when the name was not produced by
     * [fileName]. Used both to order the queue and to restore the DATE_TAKEN value when the
     * photo is finally published.
     */
    fun timestampOf(fileName: String): Long? {
        if (!fileName.startsWith(FILENAME_PREFIX) || !fileName.endsWith(FILENAME_SUFFIX)) {
            return null
        }
        val raw = fileName.removePrefix(FILENAME_PREFIX).removeSuffix(FILENAME_SUFFIX)
        if (raw.isEmpty() || raw.length > 19 || !raw.all { it.isDigit() }) return null
        return raw.toLongOrNull()
    }

    /** The app-private directory that holds unpublished captures. */
    fun directory(context: Context): File =
        File(context.filesDir, DIRECTORY_NAME).apply { if (!exists()) mkdirs() }

    /** A new private file for a capture taken at [timestamp]. */
    fun newFile(context: Context, timestamp: Long): File =
        File(directory(context), fileName(timestamp))

    /**
     * Waiting captures, oldest first.
     *
     * Empty files and names this store did not produce are skipped so that a half-written
     * file or anything else dropped in the directory can never be published.
     */
    fun pendingFiles(directory: File): List<File> = directory.listFiles()
        ?.filter { it.isFile && it.length() > 0L && timestampOf(it.name) != null }
        ?.sortedWith(compareBy<File> { timestampOf(it.name) }.thenBy { it.name })
        .orEmpty()

    /**
     * Copy every waiting capture into DCIM/Camera, oldest first, deleting the private copy
     * only after the publish succeeded. Callers must have verified that the keyguard is
     * gone: this method cannot tell, and CameraViewModel enforces it before calling.
     */
    fun publishPending(context: Context): List<Uri> =
        pendingFiles(directory(context)).mapNotNull { file ->
            val timestamp = timestampOf(file.name) ?: return@mapNotNull null
            val published = runCatching {
                StorageUtils.publishPhoto(context, file, timestamp, MIME_TYPE)
            }.onFailure {
                Log.w(TAG, "Could not publish a secure capture", it)
            }.getOrNull()

            if (published != null) file.delete()
            published
        }
}
