/*
 * SPDX-FileCopyrightText: PixelExperience-Reborn
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.display.refreshrate

import android.animation.ObjectAnimator
import android.animation.PropertyValuesHolder
import android.animation.ValueAnimator
import android.content.Context
import android.util.AttributeSet
import android.view.View
import android.view.animation.AccelerateDecelerateInterpolator
import android.widget.TextView
import androidx.preference.Preference
import androidx.preference.PreferenceViewHolder
import com.android.settings.R
import kotlin.math.ceil

/** Display settings entry of the refresh rate screen with a live badge of the current rate. */
class RefreshRatePreference
@JvmOverloads
constructor(context: Context, attrs: AttributeSet? = null) : Preference(context, attrs) {

    private var rate = 0
    private var badge: View? = null
    private var badgeText: TextView? = null
    private var dot: View? = null
    private var pulse: ObjectAnimator? = null

    // The dot pulses all the time; at rest it does so at the lowest rate of the mode.
    private val rest = RefreshRateRest { rate ->
        badgeText?.let { RefreshRateViews.requestFrameRate(it, rate) }
        dot?.let { RefreshRateViews.requestFrameRate(it, rate) }
    }

    init {
        widgetLayoutResource = R.layout.pe_refresh_rate_preference_widget
    }

    /** Updates the badge in place; the row is not rebound for every change of the rate. */
    fun setLiveRate(newRate: Int) {
        if (newRate <= 0 || newRate == rate) return
        rate = newRate
        rest.onRateChanged(newRate)
        bindRate()
    }

    /** The lowest rate of the selected mode. */
    fun setLowestRate(newRate: Int) {
        rest.lowest = newRate
    }

    override fun onBindViewHolder(holder: PreferenceViewHolder) {
        super.onBindViewHolder(holder)
        val text = holder.findViewById(R.id.pe_refresh_rate_badge_text) as TextView
        badge = holder.findViewById(R.id.pe_refresh_rate_badge)
        badgeText = text
        // Exactly as wide as three digits: a new rate must not lay out the row again, or all the
        // views around it would draw and ask for a higher refresh rate.
        text.width =
            ceil(text.paint.measureText(WIDEST)).toInt() +
                text.compoundPaddingLeft +
                text.compoundPaddingRight
        val newDot = holder.findViewById(R.id.pe_refresh_rate_badge_dot)
        if (newDot !== dot) {
            stopPulse()
            dot = newDot
            // findViewById of PreferenceViewHolder is nullable
            if (newDot != null) {
                newDot.addOnAttachStateChangeListener(
                    object : View.OnAttachStateChangeListener {
                        override fun onViewAttachedToWindow(v: View) {
                            if (v === dot) startPulse()
                        }

                        override fun onViewDetachedFromWindow(v: View) {
                            if (v === dot) stopPulse()
                        }
                    }
                )
                if (newDot.isAttachedToWindow) startPulse()
            }
        }
        bindRate()
    }

    override fun onDetached() {
        stopPulse()
        super.onDetached()
    }

    private fun bindRate() {
        val text = badgeText ?: return
        val visible = rate > 0
        badge?.visibility = if (visible) View.VISIBLE else View.GONE
        if (!visible) return
        text.text = rate.toString()
        badge?.contentDescription =
            context.getString(R.string.pe_refresh_rate_badge_description, rate)
    }

    private fun startPulse() {
        val view = dot ?: return
        if (!ValueAnimator.areAnimatorsEnabled() || pulse?.isStarted == true) return
        pulse =
            ObjectAnimator.ofPropertyValuesHolder(
                    view,
                    PropertyValuesHolder.ofFloat(View.ALPHA, 0.55f, 1f, 0.55f),
                    PropertyValuesHolder.ofFloat(View.SCALE_X, 0.92f, 1f, 0.92f),
                    PropertyValuesHolder.ofFloat(View.SCALE_Y, 0.92f, 1f, 0.92f),
                )
                .apply {
                    duration = PULSE_MS
                    repeatCount = ValueAnimator.INFINITE
                    interpolator = AccelerateDecelerateInterpolator()
                    start()
                }
        rest.start(view)
    }

    private fun stopPulse() {
        rest.stop()
        pulse?.cancel()
        pulse = null
        dot?.apply {
            alpha = 1f
            scaleX = 1f
            scaleY = 1f
        }
    }

    private companion object {
        const val WIDEST = "888"
        const val PULSE_MS = 1200L
    }
}
