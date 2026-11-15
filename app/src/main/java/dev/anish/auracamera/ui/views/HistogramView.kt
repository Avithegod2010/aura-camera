/*
 * SPDX-FileCopyrightText: Aura Camera contributors
 * SPDX-License-Identifier: Apache-2.0
 */

package dev.anish.auracamera.ui.views

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.util.AttributeSet
import android.view.View
import androidx.core.content.ContextCompat
import dev.anish.auracamera.R
import dev.anish.auracamera.utils.HistogramCalculator

/**
 * Small luma histogram used as an exposure aid in the Pro panel.
 */
class HistogramView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : View(context, attrs, defStyleAttr) {
    private val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, R.color.pixel_accent_light)
    }

    private val baselinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, R.color.pixel_text_tertiary)
        strokeWidth = 1f
    }

    private var histogram = IntArray(HistogramCalculator.BIN_COUNT)

    fun setHistogram(values: IntArray) {
        histogram = values.copyOf(HistogramCalculator.BIN_COUNT)
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        val contentWidth = width - paddingLeft - paddingRight
        val contentHeight = height - paddingTop - paddingBottom
        if (contentWidth <= 0 || contentHeight <= 0) {
            return
        }

        val baselineY = height - paddingBottom.toFloat()
        canvas.drawLine(
            paddingLeft.toFloat(),
            baselineY,
            (width - paddingRight).toFloat(),
            baselineY,
            baselinePaint,
        )

        val max = histogram.maxOrNull() ?: 0
        if (max <= 0) {
            return
        }

        val barWidth = contentWidth.toFloat() / histogram.size
        for (index in histogram.indices) {
            val barHeight = (histogram[index].toFloat() / max) * contentHeight
            val left = paddingLeft + index * barWidth
            val right = left + barWidth - 1f
            canvas.drawRect(
                left,
                baselineY - barHeight,
                right.coerceAtLeast(left + 1f),
                baselineY,
                barPaint,
            )
        }
    }
}
