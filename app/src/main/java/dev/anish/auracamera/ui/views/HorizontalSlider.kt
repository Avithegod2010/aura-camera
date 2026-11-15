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

class HorizontalSlider @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null
) : Slider(context, attrs) {
    private val drawHeight: Float
        get() = height.toFloat().coerceAtMost(32.px.toFloat())

    override fun track(): RectF {
        val trackHeight = (drawHeight / 5f).coerceAtLeast(1f)
        val centerY = height / 2f

        val left = drawHeight / 2f
        val right = width - left

        val top = centerY - trackHeight / 2f
        val bottom = centerY + trackHeight / 2f

        return RectF(left, top, right, bottom)
    }

    override fun thumb(): Triple<Float, Float, Float> {
        val track = track()
        val trackWidth = track.width()

        val cx = if (steps > 0) {
            val progress = Int.mapToRange(0..steps, progress).toFloat() / steps
            (trackWidth * progress) + track.left
        } else {
            (trackWidth * progress) + track.left
        }
        val cy = height / 2f

        return Triple(cx, cy, drawHeight / 2.15f)
    }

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
                progress = event.x.coerceIn(0f, width.toFloat()) / width
                onProgressChangedByUser?.invoke(progress)

                if (event.action == MotionEvent.ACTION_UP) {
                    performClick()
                }
            }
        }

        return true
    }
}
