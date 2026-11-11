/*
 * SPDX-FileCopyrightText: Aura Camera contributors
 * SPDX-License-Identifier: Apache-2.0
 */

package dev.anish.auracamera.utils

import android.graphics.SurfaceTexture
import android.util.Log
import android.util.Rational
import android.view.Surface
import android.view.TextureView
import androidx.camera.core.Preview
import androidx.camera.core.ViewPort
import androidx.camera.view.CameraController
import androidx.core.content.ContextCompat
import java.lang.reflect.Method

/**
 * Owns a preview Surface that survives the Activity being stopped.
 *
 * PreviewView destroys its Surface when it detaches, which makes CameraX
 * reconfigure the camera session and stop video frames. A TextureView lets us
 * keep its SurfaceTexture (`onSurfaceTextureDestroyed` returns false) and
 * reattach it when the Activity returns, so the Preview use case keeps the
 * same Surface and the VideoCapture keeps producing frames.
 */
class PersistentPreviewSurface(
    private val textureView: TextureView,
) : TextureView.SurfaceTextureListener {
    companion object {
        private val LOG_TAG = PersistentPreviewSurface::class.simpleName!!
    }

    private val executor = ContextCompat.getMainExecutor(textureView.context)

    private var surfaceTexture: SurfaceTexture? = null
    private var controller: CameraController? = null
    private var provider: Preview.SurfaceProvider? = null
    private var attachedWidth = 0
    private var attachedHeight = 0
    private var attachedRotation = -1
    private var firstFrame = false

    var onFirstFrame: (() -> Unit)? = null

    private val attachPreviewSurface: Method? = runCatching {
        CameraController::class.java.getDeclaredMethod(
            "attachPreviewSurface",
            Preview.SurfaceProvider::class.java,
            ViewPort::class.java,
        ).apply { isAccessible = true }
    }.onFailure {
        Log.w(LOG_TAG, "Unable to access CameraX preview surface bridge", it)
    }.getOrNull()

    init {
        textureView.surfaceTextureListener = this
    }

    fun attach(controller: CameraController, force: Boolean = false) {
        this.controller = controller
        if (force) {
            attachedWidth = 0
            attachedHeight = 0
            attachedRotation = -1
        }
        attachIfReady()
    }

    override fun onSurfaceTextureAvailable(
        surfaceTexture: SurfaceTexture,
        width: Int,
        height: Int,
    ) {
        val saved = this.surfaceTexture
        if (saved != null && saved !== surfaceTexture) {
            // The TextureView created a new texture after reattaching. Swap the
            // persistent texture back in; the camera still renders into it.
            textureView.setSurfaceTexture(saved)
        } else {
            this.surfaceTexture = surfaceTexture
        }

        ensureProvider()
        attachIfReady()
    }

    override fun onSurfaceTextureSizeChanged(
        surfaceTexture: SurfaceTexture,
        width: Int,
        height: Int,
    ) {
        attachIfReady()
    }

    override fun onSurfaceTextureDestroyed(surfaceTexture: SurfaceTexture): Boolean {
        // Keep the SurfaceTexture (and the Surface CameraX is writing into)
        // alive while the Activity is in the background.
        this.surfaceTexture = surfaceTexture
        return false
    }

    override fun onSurfaceTextureUpdated(surfaceTexture: SurfaceTexture) {
        if (!firstFrame) {
            firstFrame = true
            onFirstFrame?.invoke()
        }
    }

    private fun ensureProvider() {
        if (provider != null) {
            return
        }

        provider = Preview.SurfaceProvider { request ->
            val texture = surfaceTexture
            if (texture == null) {
                request.willNotProvideSurface()
                return@SurfaceProvider
            }

            texture.setDefaultBufferSize(
                request.resolution.width,
                request.resolution.height,
            )
            val surface = Surface(texture)
            request.provideSurface(surface, executor) {
                surface.release()
            }
        }
    }

    private fun attachIfReady() {
        val controller = controller ?: return
        val provider = provider ?: return
        val attach = attachPreviewSurface ?: return

        val width = textureView.width
        val height = textureView.height
        if (width <= 0 || height <= 0) {
            return
        }

        val rotation = textureView.display?.rotation ?: Surface.ROTATION_0
        if (width == attachedWidth && height == attachedHeight &&
            rotation == attachedRotation
        ) {
            return
        }

        try {
            attach.invoke(
                controller,
                provider,
                ViewPort.Builder(Rational(width, height), rotation).build(),
            )
            attachedWidth = width
            attachedHeight = height
            attachedRotation = rotation
        } catch (exception: Throwable) {
            Log.w(LOG_TAG, "Unable to attach persistent preview surface", exception)
        }
    }
}
