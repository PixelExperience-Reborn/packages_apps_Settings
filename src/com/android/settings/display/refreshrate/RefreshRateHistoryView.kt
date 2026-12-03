/*
 * SPDX-FileCopyrightText: PixelExperience-Reborn
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.display.refreshrate

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.util.AttributeSet
import android.view.View
import android.view.animation.PathInterpolator
import androidx.core.graphics.ColorUtils

/**
 * The last [BARS] samples of the refresh rate, newest on the right. A bar is as tall as its rate
 * relative to the highest rate and brighter for a higher rate.
 */
class RefreshRateHistoryView
@JvmOverloads
constructor(context: Context, attrs: AttributeSet? = null) : View(context, attrs) {

    private val density = resources.displayMetrics.density
    private val gap = 4 * density
    private val radius = 3 * density
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val fromHeights = FloatArray(BARS) { EMPTY_HEIGHT }
    private val toHeights = FloatArray(BARS) { EMPTY_HEIGHT }
    private val fromColors = IntArray(BARS)
    private val toColors = IntArray(BARS)
    private var progress = 1f
    private var cardColor = 0
    private var barColor = 0
    private var emptyColor = 0
    private val animator =
        ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 350
            interpolator = PathInterpolator(0.2f, 0.8f, 0.2f, 1f)
            addUpdateListener {
                progress = it.animatedValue as Float
                invalidate()
            }
        }

    init {
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
        RefreshRateViews.requestLowFrameRate(this)
    }

    /** [bar] is the color of the highest rate, drawn on [card]; [empty] fills missing samples. */
    fun setColors(card: Int, bar: Int, empty: Int) {
        cardColor = card
        barColor = bar
        emptyColor = empty
        toColors.fill(empty)
        fromColors.fill(empty)
        invalidate()
    }

    /** Oldest first; fewer than [BARS] samples leave empty bars on the left. */
    fun setSamples(samples: List<Int>, rates: IntArray) {
        if (rates.isEmpty()) return
        for (i in 0 until BARS) {
            fromHeights[i] = lerp(fromHeights[i], toHeights[i], progress)
            fromColors[i] = ColorUtils.blendARGB(fromColors[i], toColors[i], progress)
        }
        val offset = BARS - samples.size.coerceAtMost(BARS)
        val recent = samples.takeLast(BARS)
        for (i in 0 until BARS) {
            val rate = if (i >= offset) recent[i - offset] else 0
            if (rate <= 0) {
                toHeights[i] = EMPTY_HEIGHT
                toColors[i] = emptyColor
            } else {
                toHeights[i] = (rate.toFloat() / rates.last()).coerceIn(EMPTY_HEIGHT, 1f)
                toColors[i] = ColorUtils.blendARGB(cardColor, barColor, level(rate, rates))
            }
        }
        if (ValueAnimator.areAnimatorsEnabled() && isAttachedToWindow) {
            progress = 0f
            animator.start()
        } else {
            progress = 1f
            invalidate()
        }
    }

    override fun onDraw(canvas: Canvas) {
        val barWidth = (width - gap * (BARS - 1)) / BARS
        if (barWidth <= 0f) return
        for (i in 0 until BARS) {
            val h = lerp(fromHeights[i], toHeights[i], progress) * height
            val left = i * (barWidth + gap)
            paint.color = ColorUtils.blendARGB(fromColors[i], toColors[i], progress)
            canvas.drawRoundRect(left, height - h, left + barWidth, height.toFloat(), radius,
                radius, paint)
        }
    }

    override fun onDetachedFromWindow() {
        animator.cancel()
        super.onDetachedFromWindow()
    }

    companion object {
        const val BARS = 26
        private const val EMPTY_HEIGHT = 0.08f

        private fun lerp(a: Float, b: Float, f: Float) = a + (b - a) * f

        /** 1 for the highest rate, 0.35 for the lowest and 0.65 between them. */
        @JvmStatic
        fun level(rate: Int, rates: IntArray): Float =
            when {
                rate >= rates.last() -> 1f
                rate > rates.first() -> 0.65f
                else -> 0.35f
            }
    }
}
