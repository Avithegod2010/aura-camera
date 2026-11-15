/*
 * SPDX-FileCopyrightText: Aura Camera contributors
 * SPDX-License-Identifier: Apache-2.0
 */

package dev.anish.auracamera.utils

import android.content.ContentResolver
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.util.Log
import androidx.exifinterface.media.ExifInterface
import dev.anish.auracamera.models.Transform
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.math.roundToInt
import java.io.File
import java.io.FileInputStream
import java.io.InputStream

/**
 * A Pixel-inspired tone and colour grade for stills.
 *
 * This is deliberately a post-capture grade, not a pretend HDR+ pipeline. It
 * runs after CameraX/Samsung produce a JPEG, keeps the metadata, and applies:
 *
 *  - a gentle filmic S-curve with lifted shadows and rolled-off highlights
 *  - a touch of warmth in the midtones and a cooler blue channel
 *  - a small contrast/saturation lift without crushing blacks
 *
 * Pixels are transformed row by row so a 12 MP photo never needs a second
 * full-size integer buffer. High-resolution captures are skipped rather than
 * risking an out-of-memory kill.
 */
object PixelLookProcessor {
    private const val TAG = "PixelLookProcessor"

    private const val JPEG_QUALITY = 97
    private const val MAX_PIXELS = 16_000_000L

    private val mutex = Mutex()

    /**
     * Per-channel 8-bit lookup tables. Building them once keeps the pixel loop
     * to three array reads and no floating point work.
     */
    private val redLut = buildLut(redGain = 1.018f)
    private val greenLut = buildLut(redGain = 0.999f)
    private val blueLut = buildLut(redGain = 0.984f)

    internal fun buildLut(redGain: Float): IntArray = IntArray(256) { value ->
        val input = value / 255f

        // Smoothstep-based S-curve, mixed with the original so the grade stays
        // subtle instead of looking like a phone filter.
        val smooth = input * input * (3f - 2f * input)
        var output = input + (smooth - input) * 0.34f

        // Lift the toe and roll off the shoulder like a soft print curve.
        output += 0.011f * (1f - output) * (1f - output)
        if (output > 0.84f) {
            output = 0.84f + (output - 0.84f) * 0.82f
        }

        (output * redGain * 255f).roundToInt().coerceIn(0, 255)
    }

    private val EXIF_TAGS = arrayOf(
        ExifInterface.TAG_MAKE,
        ExifInterface.TAG_MODEL,
        ExifInterface.TAG_DATETIME,
        ExifInterface.TAG_DATETIME_ORIGINAL,
        ExifInterface.TAG_DATETIME_DIGITIZED,
        ExifInterface.TAG_EXPOSURE_TIME,
        ExifInterface.TAG_F_NUMBER,
        ExifInterface.TAG_PHOTOGRAPHIC_SENSITIVITY,
        ExifInterface.TAG_FOCAL_LENGTH,
        ExifInterface.TAG_FLASH,
        ExifInterface.TAG_WHITE_BALANCE,
        ExifInterface.TAG_SCENE_CAPTURE_TYPE,
        ExifInterface.TAG_EXPOSURE_BIAS_VALUE,
        ExifInterface.TAG_METERING_MODE,
        ExifInterface.TAG_IMAGE_DESCRIPTION,
        ExifInterface.TAG_GPS_LATITUDE,
        ExifInterface.TAG_GPS_LATITUDE_REF,
        ExifInterface.TAG_GPS_LONGITUDE,
        ExifInterface.TAG_GPS_LONGITUDE_REF,
        ExifInterface.TAG_GPS_ALTITUDE,
        ExifInterface.TAG_GPS_ALTITUDE_REF,
        ExifInterface.TAG_GPS_TIMESTAMP,
        ExifInterface.TAG_GPS_DATESTAMP,
        ExifInterface.TAG_GPS_PROCESSING_METHOD,
    )

    /**
     * Apply the grade to a MediaStore JPEG.
     *
     * The call is serialized so a burst cannot decode several full-size
     * bitmaps at once. Large high-resolution captures are skipped rather than
     * risking an out-of-memory crash.
     */
    suspend fun apply(context: Context, uri: Uri) = mutex.withLock {
        val startedAt = System.currentTimeMillis()
        val resolver = context.contentResolver

        val bounds = BitmapFactory.Options().apply {
            inJustDecodeBounds = true
        }
        resolver.openReadStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, bounds)
        } ?: run {
            Log.d(TAG, "Could not open $uri for bounds")
            return@withLock
        }

        val pixels = bounds.outWidth.toLong() * bounds.outHeight.toLong()
        if (pixels <= 0L || pixels > MAX_PIXELS) {
            Log.d(TAG, "Skipping ${bounds.outWidth}x${bounds.outHeight} capture")
            return@withLock
        }

        val transform = resolver.openReadStream(uri)?.use {
            ExifUtils.getTransform(it)
        } ?: Transform.DEFAULT

        val originalExif = resolver.openReadStream(uri)?.use {
            ExifInterface(it)
        }

        // Keep a copy of the original JPEG so a failed encode can never leave
        // the user with a truncated photo. Captures above 16 MP are skipped
        // earlier, so this stays within a few megabytes.
        val originalBytes = resolver.openReadStream(uri)?.use { it.readBytes() }

        val decoded = resolver.openReadStream(uri)?.use {
            BitmapFactory.decodeStream(
                it,
                null,
                BitmapFactory.Options().apply {
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                    inMutable = true
                },
            )
        } ?: run {
            Log.d(TAG, "Could not decode $uri")
            return@withLock
        }

        val oriented = if (transform == Transform.DEFAULT) {
            decoded
        } else {
            Bitmap.createBitmap(
                decoded,
                0,
                0,
                decoded.width,
                decoded.height,
                transform.toMatrix(),
                true,
            ).also {
                if (it !== decoded) {
                    decoded.recycle()
                }
            }
        }

        val working = if (oriented.isMutable) {
            oriented
        } else {
            oriented.copy(Bitmap.Config.ARGB_8888, true).also {
                oriented.recycle()
            }
        } ?: return@withLock

        try {
            applyToneCurve(working)

            resolver.openOutputStream(uri, "wt")?.use { stream ->
                working.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, stream)
            }

            resolver.openFileDescriptor(uri, "rw")?.use { descriptor ->
                val newExif = ExifInterface(descriptor.fileDescriptor)

                originalExif?.let { source ->
                    EXIF_TAGS.forEach { tag ->
                        source.getAttribute(tag)?.let { value ->
                            newExif.setAttribute(tag, value)
                        }
                    }
                }

                newExif.setAttribute(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL.toString(),
                )
                newExif.setAttribute(ExifInterface.TAG_SOFTWARE, "Aura Camera")
                newExif.saveAttributes()
            }

            Log.d(
                TAG,
                "Graded ${working.width}x${working.height} " +
                        "in ${System.currentTimeMillis() - startedAt} ms",
            )
        } catch (throwable: Throwable) {
            // Put the untouched capture back if anything after the decode failed.
            runCatching {
                originalBytes?.let { bytes ->
                    resolver.openOutputStream(uri, "wt")?.use { stream ->
                        stream.write(bytes)
                    }
                }
            }.onFailure {
                Log.e(TAG, "Could not restore the original capture", it)
            }
            throw throwable
        } finally {
            working.recycle()
        }
    }

    /**
     * Apply the grade to an app-private capture file.
     *
     * This is the path used by the camera: the JPEG is captured to the cache,
     * graded here, and only then published to MediaStore. Reading through
     * ContentResolver is avoided entirely because some Samsung builds refuse
     * openInputStream() for the app's own fresh media URI.
     */
    suspend fun applyToFile(file: File) = mutex.withLock {
        val startedAt = System.currentTimeMillis()

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        val pixels = bounds.outWidth.toLong() * bounds.outHeight.toLong()
        if (pixels <= 0L || pixels > MAX_PIXELS) {
            Log.d(TAG, "Skipping ${bounds.outWidth}x${bounds.outHeight} capture")
            return@withLock
        }

        val transform = runCatching {
            FileInputStream(file).use { ExifUtils.getTransform(it) }
        }.getOrDefault(Transform.DEFAULT)

        val originalExif = runCatching { ExifInterface(file) }.getOrNull()
        val originalBytes = runCatching { file.readBytes() }.getOrNull()

        val decoded = BitmapFactory.decodeFile(
            file.absolutePath,
            BitmapFactory.Options().apply {
                inPreferredConfig = Bitmap.Config.ARGB_8888
                inMutable = true
            },
        ) ?: run {
            Log.d(TAG, "Could not decode ${file.absolutePath}")
            return@withLock
        }

        val oriented = if (transform == Transform.DEFAULT) {
            decoded
        } else {
            Bitmap.createBitmap(
                decoded,
                0,
                0,
                decoded.width,
                decoded.height,
                transform.toMatrix(),
                true,
            ).also {
                if (it !== decoded) {
                    decoded.recycle()
                }
            }
        }

        val working = if (oriented.isMutable) {
            oriented
        } else {
            oriented.copy(Bitmap.Config.ARGB_8888, true).also {
                oriented.recycle()
            }
        } ?: return@withLock

        try {
            applyToneCurve(working)

            file.outputStream().use { stream ->
                working.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, stream)
            }

            val newExif = ExifInterface(file)
            originalExif?.let { source ->
                EXIF_TAGS.forEach { tag ->
                    source.getAttribute(tag)?.let { value ->
                        newExif.setAttribute(tag, value)
                    }
                }
            }
            newExif.setAttribute(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL.toString(),
            )
            newExif.setAttribute(ExifInterface.TAG_SOFTWARE, "Aura Camera")
            newExif.saveAttributes()

            Log.d(
                TAG,
                "Graded file ${working.width}x${working.height} " +
                        "in ${System.currentTimeMillis() - startedAt} ms",
            )
        } catch (throwable: Throwable) {
            runCatching {
                originalBytes?.let { bytes ->
                    file.outputStream().use { it.write(bytes) }
                }
            }.onFailure {
                Log.e(TAG, "Could not restore ${file.absolutePath}", it)
            }
            throw throwable
        } finally {
            working.recycle()
        }
    }

    private fun ContentResolver.openReadStream(uri: Uri): InputStream? {
        openInputStream(uri)?.let { return it }

        // Some Samsung MediaStore URIs refuse openInputStream() for the app's
        // own capture even though the provider can open the file. Fall back to
        // the file descriptor before giving up.
        return openFileDescriptor(uri, "r")?.let {
            Log.d(TAG, "Using file descriptor fallback for $uri")
            ParcelFileDescriptor.AutoCloseInputStream(it)
        }
    }

    private fun applyToneCurve(bitmap: Bitmap) {
        val width = bitmap.width
        val height = bitmap.height
        val row = IntArray(width)

        for (y in 0 until height) {
            bitmap.getPixels(row, 0, width, 0, y, width, 1)

            for (x in row.indices) {
                val color = row[x]
                val alpha = color and 0xFF000000.toInt()
                val r = redLut[(color shr 16) and 0xFF]
                val g = greenLut[(color shr 8) and 0xFF]
                val b = blueLut[color and 0xFF]

                // A restrained saturation lift; luminance is approximated with
                // integer weights so this stays fast on a 12 MP JPEG.
                val luma = (r * 54 + g * 183 + b * 19) shr 8
                row[x] = alpha or
                        (((luma + ((r - luma) * 104 shr 7)).coerceIn(0, 255)) shl 16) or
                        (((luma + ((g - luma) * 104 shr 7)).coerceIn(0, 255)) shl 8) or
                        ((luma + ((b - luma) * 104 shr 7)).coerceIn(0, 255))
            }

            bitmap.setPixels(row, 0, width, 0, y, width, 1)
        }
    }
}
