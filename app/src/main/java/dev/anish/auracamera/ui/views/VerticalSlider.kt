/*
 * SPDX-FileCopyrightText: The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package dev.anish.auracamera.ui.views

import android.content.Context
import android.graphics.RectF
import android.util.AttributeSet
import android.view.MotionEvent
import dev.anish.auracamera.ext.mapToRange
import dev.anish.auracamera.ext.px

class VerticalSlider @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null, defStyleAttr: Int = 0
) : Slider(context, attrs, defStyleAttr) {
    private val drawWidth: Float
        get() = width.toFloat().coerceAtMost(32.px.toFloat())

    @Suppress("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent?): Boolean {
        super.onTouchEvent(event)

        if (!isEnabled) {
            return false
        }

        when (event?.action) {
            MotionEvent.ACTION_DOWN,
            MotionEvent.ACTION_MOVE,
            MotionEvent.ACTION_UP -> {
                progress = (height - event.y.coerceIn(0f, height.toFloat())) / height
                onProgressChangedByUser?.invoke(progress)

                if (event.action == MotionEvent.ACTION_UP) {
                    performClick()
                }
            }
        }

        return true
    }

    override fun track(): RectF {
        val trackWidth = (drawWidth / 5f).coerceAtLeast(1f)

        val centerX = width / 2f
        val left = centerX - trackWidth / 2f
        val right = centerX + trackWidth / 2f

        val top = drawWidth / 2f
        val bottom = height - top

        return RectF(left, top, right, bottom)
    }

    override fun thumb(): Triple<Float, Float, Float> {
        val track = track()
        val trackHeight = track.height()

        val cx = width / 2f
        val cy = if (steps > 0) {
            val progress = Int.mapToRange(0..steps, progress).toFloat() / steps
            (trackHeight - (trackHeight * progress)) + track.top
        } else {
            (trackHeight - (trackHeight * progress)) + track.top
        }

        return Triple(cx, cy, drawWidth / 2.15f)
    }
}
