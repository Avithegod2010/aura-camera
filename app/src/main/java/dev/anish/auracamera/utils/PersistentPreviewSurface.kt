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
import android.view.View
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
 *
 * The bridge is deliberately defensive: the CameraX attach method is private,
 * the TextureView can hand us a different SurfaceTexture after a detach, and
 * the display rotation can change while the Activity is stopped. Failures are
 * logged and retried on the next surface callback instead of leaving a blank
 * preview.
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
    private var viewPortAspectRatio = Rational(3, 4)
    private var attachedKey: PreviewAttachKey? = null
    private var firstFrameGate = PreviewFrameGate()
    private var released = false
    private var swappingSurfaceTexture = false

    private val attachStateListener = object : View.OnAttachStateChangeListener {
        override fun onViewAttachedToWindow(view: View) {
            // The display is not guaranteed to be available in the same frame
            // the view is attached, so retry once layout has settled.
            view.post { attachIfReady() }
        }

        override fun onViewDetachedFromWindow(view: View) = Unit
    }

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
        textureView.addOnAttachStateChangeListener(attachStateListener)
    }

    fun attach(controller: CameraController, force: Boolean = false) {
        if (released) {
            return
        }

        this.controller = controller
        if (force) {
            attachedKey = null
            firstFrameGate = PreviewFrameGate()
        }
        attachIfReady()
    }

    fun setAspectRatio(aspectRatio: Rational) {
        if (released || viewPortAspectRatio == aspectRatio) {
            return
        }

        viewPortAspectRatio = aspectRatio
        attachedKey = null
        firstFrameGate = PreviewFrameGate()
        attachIfReady()
    }

    override fun onSurfaceTextureAvailable(
        surfaceTexture: SurfaceTexture,
        width: Int,
        height: Int,
    ) {
        if (released) {
            return
        }

        val saved = this.surfaceTexture
        if (saved != null && saved !== surfaceTexture) {
            // The TextureView created a new texture after reattaching. Swap the
            // persistent texture back in; the camera still renders into it.
            // setSurfaceTexture releases the texture it is replacing, so do not
            // release the newly provided texture ourselves.
            val swapped = if (swappingSurfaceTexture) {
                false
            } else {
                swappingSurfaceTexture = true
                try {
                    runCatching { textureView.setSurfaceTexture(saved) }
                        .onFailure {
                            Log.w(LOG_TAG, "Unable to restore persistent preview surface", it)
                        }
                        .isSuccess
                } finally {
                    swappingSurfaceTexture = false
                }
            }

            if (!swapped) {
                // Keep the new texture instead of leaving the view pointing at
                // a texture we cannot restore.
                runCatching { saved.release() }
                this.surfaceTexture = surfaceTexture
            }
        } else {
            this.surfaceTexture = surfaceTexture
        }

        firstFrameGate = PreviewFrameGate()
        ensureProvider()
        attachIfReady()
    }

    override fun onSurfaceTextureSizeChanged(
        surfaceTexture: SurfaceTexture,
        width: Int,
        height: Int,
    ) {
        if (released) {
            return
        }
        attachIfReady()
    }

    override fun onSurfaceTextureDestroyed(surfaceTexture: SurfaceTexture): Boolean {
        if (released) {
            // The bridge has been disposed; let the TextureView release it.
            this.surfaceTexture = null
            return true
        }

        // Keep the SurfaceTexture (and the Surface CameraX is writing into)
        // alive while the Activity is in the background. release() is
        // responsible for releasing it when the Activity is finished.
        this.surfaceTexture = surfaceTexture
        return false
    }

    override fun onSurfaceTextureUpdated(surfaceTexture: SurfaceTexture) {
        if (released) {
            return
        }

        if (firstFrameGate.onFrame()) {
            onFirstFrame?.invoke()
        }
    }

    /**
     * Release the retained SurfaceTexture. Safe to call more than once.
     *
     * If the TextureView is still attached, its destroy callback will release
     * the texture; otherwise the bridge releases it now.
     */
    fun release() {
        if (released) {
            return
        }

        released = true
        textureView.removeOnAttachStateChangeListener(attachStateListener)
        controller = null
        provider = null
        attachedKey = null
        firstFrameGate = PreviewFrameGate()

        val texture = surfaceTexture
        surfaceTexture = null
        if (texture != null && !textureView.isAttachedToWindow) {
            runCatching { texture.release() }
        }
    }

    private fun ensureProvider() {
        if (provider != null) {
            return
        }

        provider = Preview.SurfaceProvider { request ->
            val texture = surfaceTexture
            if (texture == null || texture.isReleased) {
                request.willNotProvideSurface()
                return@SurfaceProvider
            }

            try {
                texture.setDefaultBufferSize(
                    request.resolution.width,
                    request.resolution.height,
                )
                val surface = Surface(texture)
                request.provideSurface(surface, executor) {
                    surface.release()
                }
            } catch (exception: Throwable) {
                Log.w(LOG_TAG, "Unable to provide preview surface", exception)
                request.willNotProvideSurface()
            }
        }
    }

    private fun attachIfReady() {
        if (released) {
            return
        }

        val controller = controller ?: return
        val provider = provider ?: return
        val attach = attachPreviewSurface ?: return

        val rotation = textureView.display?.rotation ?: Surface.ROTATION_0
        val key = PreviewAttachKey(
            aspectWidth = viewPortAspectRatio.numerator,
            aspectHeight = viewPortAspectRatio.denominator,
            rotation = rotation,
        )
        if (key == attachedKey) {
            return
        }

        try {
            attach.invoke(
                controller,
                provider,
                ViewPort.Builder(viewPortAspectRatio, rotation).build(),
            )
            attachedKey = key
        } catch (exception: Throwable) {
            // Leave the key unset so the next surface/attach callback retries.
            attachedKey = null
            Log.w(LOG_TAG, "Unable to attach persistent preview surface", exception)
        }
    }
}

internal data class PreviewAttachKey(
    val aspectWidth: Int,
    val aspectHeight: Int,
    val rotation: Int,
)

internal class PreviewFrameGate {
    private var waitingForFrame = true

    fun onFrame(): Boolean {
        if (!waitingForFrame) {
            return false
        }

        waitingForFrame = false
        return true
    }
}
