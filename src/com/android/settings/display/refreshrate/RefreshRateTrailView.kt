/*
 * SPDX-FileCopyrightText: PixelExperience-Reborn
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.display.refreshrate

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.os.SystemClock
import android.util.AttributeSet
import android.view.View
import android.view.animation.PathInterpolator
import kotlin.math.roundToInt

/**
 * A dot that slides across the hero card with ghost copies behind it. The ghosts trail the dot
 * by one frame of the current refresh rate, so a lower rate leaves a wider trail.
 */
class RefreshRateTrailView
@JvmOverloads
constructor(context: Context, attrs: AttributeSet? = null) : View(context, attrs) {

    private val density = resources.displayMetrics.density
    private val leadSize = 18 * density
    private val ghostSize = 14 * density
    private val trackHeight = 2 * density
    private val easing = PathInterpolator(0.45f, 0f, 0.55f, 1f)
    private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var startTime = SystemClock.uptimeMillis()
    private var running = false

    /** Refresh rate the trail is drawn for. */
    var rate: Int = 120
        set(value) {
            if (value <= 0 || value == field) return
            field = value
            invalidate()
        }

    init {
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
        // Continuous decoration: it must not hold the display at its peak rate, so the
        // indicator above it shows what the screen does when nothing else moves.
        RefreshRateViews.requestLowFrameRate(this)
    }

    fun setColors(dot: Int, track: Int) {
        dotPaint.color = dot
        trackPaint.color = track
        invalidate()
    }

    fun setRunning(run: Boolean) {
        if (running == run) return
        running = run
        if (run) invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val centerY = height / 2f
        canvas.drawRoundRect(
            0f,
            centerY - trackHeight / 2,
            width.toFloat(),
            centerY + trackHeight / 2,
            trackHeight / 2,
            trackHeight / 2,
            trackPaint,
        )
        val travel = (width - leadSize).coerceAtLeast(0f)
        val animate = running && ValueAnimator.areAnimatorsEnabled()
        val now: Long = if (animate) SystemClock.uptimeMillis() - startTime else CYCLE_MS / 4
        val step = (TRAIL_SPAN_MS / rate).roundToInt()
        val baseAlpha = dotPaint.alpha
        for (i in GHOSTS downTo 0) {
            val t = now - i * step
            val phase = Math.floorMod(t, CYCLE_MS).toFloat()
            val fraction =
                if (phase < HALF_CYCLE_MS) phase / HALF_CYCLE_MS
                else (CYCLE_MS - phase) / HALF_CYCLE_MS
            val size = if (i == 0) leadSize else ghostSize
            val alpha = if (i == 0) 1f else 0.55f - i * 0.09f
            dotPaint.alpha = (baseAlpha * alpha).roundToInt()
            canvas.drawCircle(
                easing.getInterpolation(fraction) * travel + size / 2,
                centerY,
                size / 2,
                dotPaint,
            )
        }
        dotPaint.alpha = baseAlpha
        if (animate && isAttachedToWindow && windowVisibility == VISIBLE) {
            postInvalidateOnAnimation()
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        startTime = SystemClock.uptimeMillis()
    }

    private companion object {
        const val GHOSTS = 5
        const val CYCLE_MS = 2800L
        const val HALF_CYCLE_MS = 1400f
        const val TRAIL_SPAN_MS = 3000f
    }
}
