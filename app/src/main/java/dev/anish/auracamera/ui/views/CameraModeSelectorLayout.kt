/*
 * SPDX-FileCopyrightText: Aura Camera contributors
 * SPDX-License-Identifier: Apache-2.0
 */

package dev.anish.auracamera.ui.views

import android.animation.ValueAnimator
import android.content.Context
import android.util.AttributeSet
import android.view.LayoutInflater
import android.view.animation.PathInterpolator
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import androidx.appcompat.widget.AppCompatTextView
import androidx.camera.extensions.ExtensionMode
import androidx.core.view.doOnLayout
import androidx.core.view.isInvisible
import androidx.core.view.isVisible
import com.google.android.material.button.MaterialButton
import dev.anish.auracamera.R
import dev.anish.auracamera.ext.px
import dev.anish.auracamera.models.CameraState
import dev.anish.auracamera.ui.CameraStyle
import dev.anish.auracamera.utils.Haptics
import dev.anish.auracamera.utils.TimeUtils
import kotlin.reflect.cast

/**
 * Pixel-style mode carousel.
 *
 * The labels live inside a horizontal scroll view so the list can grow without
 * squeezing the common modes, while the white selection pill animates between
 * labels. The carousel deliberately keeps the current mode clickable: tapping
 * it again is a cheap no-op and avoids a dead-looking disabled label.
 */
class CameraModeSelectorLayout @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null
) : FrameLayout(context, attrs) {
    // Views
    private val cameraModeButtonsLinearLayout by lazy {
        findViewById<LinearLayout>(R.id.cameraModeButtonsLinearLayout)
    }
    private val cameraModeHighlightButton by lazy {
        findViewById<MaterialButton>(R.id.cameraModeHighlightButton)
    }
    private val modeScrollView by lazy {
        findViewById<HorizontalScrollView>(R.id.modeScrollView)
    }
    private val videoDurationButton by lazy {
        findViewById<MaterialButton>(R.id.videoDurationButton)
    }

    // System services
    private val layoutInflater by lazy { context.getSystemService(LayoutInflater::class.java) }

    private val styleToButton = mutableMapOf<CameraStyle, AppCompatTextView>()

    private var currentStyle = CameraStyle.PHOTO
    private var inQrMode = false
    private var supportedExtensionModes: Set<Int>? = null
    private var inSingleCaptureMode = false
    private var videoAllowed = true
    private var cameraState = CameraState.IDLE

    var onStyleSelectedCallback: (style: CameraStyle) -> Unit = {}

    init {
        inflate(context, R.layout.camera_mode_selector_layout, this)

        for (style in CameraStyle.entries) {
            styleToButton[style] = AppCompatTextView::class.cast(
                layoutInflater.inflate(
                    R.layout.camera_mode_button, this, false
                )
            ).apply {
                setText(style.labelRes)
                setOnClickListener {
                    Haptics.tick(this)
                    onStyleSelectedCallback(style)
                }
            }.also {
                cameraModeButtonsLinearLayout.addView(it)
            }
        }

        // Position the highlight once the buttons have been measured.
        doOnLayout {
            updateHighlight(false)
            scrollToCurrentStyle(false)
            post {
                updateHighlight(false)
                scrollToCurrentStyle(false)
            }
        }
    }

    fun setCurrentStyle(style: CameraStyle) {
        val safeStyle = if (isStyleSupported(style)) style else CameraStyle.PHOTO
        val changed = currentStyle != safeStyle
        currentStyle = safeStyle
        updateButtons()
        if (changed) {
            updateHighlight(true)
            scrollToCurrentStyle(true)
        } else {
            post {
                updateHighlight(false)
                scrollToCurrentStyle(false)
            }
        }
    }

    fun setSupportedExtensionModes(modes: Set<Int>) {
        supportedExtensionModes = modes
        updateButtons()

        // The current style can become unsupported after a camera/lens change.
        if (!isStyleSupported(currentStyle)) {
            setCurrentStyle(CameraStyle.PHOTO)
        }
    }

    fun setQrMode(inQrMode: Boolean) {
        this.inQrMode = inQrMode
        updateButtons()
    }

    fun setInSingleCaptureMode(inSingleCaptureMode: Boolean) {
        this.inSingleCaptureMode = inSingleCaptureMode
        updateButtons()
    }

    /**
     * Hide the Video label for sessions that cannot record (the lock-screen camera), so the
     * carousel does not offer a mode the capture path will refuse.
     */
    fun setVideoAllowed(videoAllowed: Boolean) {
        if (this.videoAllowed == videoAllowed) return
        this.videoAllowed = videoAllowed

        if (!isStyleSupported(currentStyle)) {
            setCurrentStyle(CameraStyle.PHOTO)
        } else {
            updateButtons()
        }
    }

    fun setCameraState(cameraState: CameraState) {
        this.cameraState = cameraState

        // Update video duration button
        videoDurationButton.isVisible = cameraState.isRecordingVideo

        updateButtons()
    }

    fun setVideoRecordingDuration(duration: Long) {
        videoDurationButton.text = TimeUtils.convertNanosToString(duration)
    }

    private fun updateButtons() {
        val interacting = cameraState.isRecordingVideo || inSingleCaptureMode

        cameraModeHighlightButton.isInvisible = interacting ||
                !isStyleSupported(currentStyle)

        styleToButton.forEach { (style, button) ->
            val supported = isStyleSupported(style)
            button.isInvisible = interacting
            button.isEnabled = supported && !interacting
            button.isSelected = style == currentStyle
            button.alpha = when {
                !supported -> 0.38f
                style == currentStyle -> 1f
                else -> 0.82f
            }
        }
    }

    private fun isStyleSupported(style: CameraStyle): Boolean {
        if (style == CameraStyle.VIDEO && !videoAllowed) return false

        val extensionMode = style.extensionMode ?: return true
        if (extensionMode == ExtensionMode.NONE) return true
        return supportedExtensionModes?.contains(extensionMode) != false
    }

    private fun updateHighlight(animate: Boolean) {
        val button = styleToButton[currentStyle] ?: return
        if (button.width == 0) return

        val targetX = cameraModeButtonsLinearLayout.x + button.x
        val targetWidth = button.width

        if (!animate || cameraModeHighlightButton.width == 0) {
            cameraModeHighlightButton.x = targetX
            cameraModeHighlightButton.width = targetWidth
            return
        }

        val interpolator = PathInterpolator(0.2f, 0f, 0f, 1f)

        ValueAnimator.ofFloat(cameraModeHighlightButton.x, targetX).apply {
            addUpdateListener { valueAnimator ->
                cameraModeHighlightButton.x = valueAnimator.animatedValue as Float
            }
            duration = 220
            this.interpolator = interpolator
        }.start()

        ValueAnimator.ofInt(cameraModeHighlightButton.width, targetWidth).apply {
            addUpdateListener { valueAnimator ->
                cameraModeHighlightButton.width = valueAnimator.animatedValue as Int
            }
            duration = 220
            this.interpolator = interpolator
        }.start()
    }

    private fun scrollToCurrentStyle(animate: Boolean) {
        val button = styleToButton[currentStyle] ?: return
        if (button.width == 0 || modeScrollView.width == 0) return

        val buttonCenter = (cameraModeButtonsLinearLayout.x + button.x + button.width / 2f)
        val target = (buttonCenter - modeScrollView.width / 2f).toInt().coerceAtLeast(0)

        if (animate) {
            modeScrollView.smoothScrollTo(target, 0)
        } else {
            modeScrollView.scrollTo(target, 0)
        }
    }
}
