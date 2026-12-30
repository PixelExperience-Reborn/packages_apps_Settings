/*
 * SPDX-FileCopyrightText: PixelExperience-Reborn
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.display.refreshrate

import android.view.View
import android.view.ViewGroup
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.RadioButton

/** Small helpers shared by the refresh rate screen and its entry in Display settings. */
object RefreshRateViews {

    /**
     * Lets [view] redraw at [rate], the lowest rate of the selected mode. A view that shows the
     * rate would otherwise hold the display at its peak rate with its own redraws. It has to be a
     * rate in Hz: on a display that switches between modes SurfaceFlinger ignores the frame rate
     * categories, but takes a rate while no view of the window asks for a category.
     * A [rate] of 0 takes the request back.
     */
    @JvmStatic
    fun requestFrameRate(view: View, rate: Int) {
        if (android.view.flags.Flags.toolkitSetFrameRateReadOnly()) {
            view.setRequestedFrameRate(asRequest(rate))
        }
    }

    /**
     * [requestFrameRate] for every view of the window of [view], also those added later: a text
     * that changes its width makes all its parents draw again, and each of them has a vote.
     */
    @JvmStatic
    fun requestWindowFrameRate(view: View, rate: Int) {
        if (android.view.flags.Flags.toolkitViewgroupSetRequestedFrameRateApi()) {
            (view.rootView as? ViewGroup)?.propagateRequestedFrameRate(
                asRequest(rate),
                /* forceOverride= */ false,
            )
        }
    }

    private fun asRequest(rate: Int): Float =
        if (rate > 0) rate.toFloat() else View.REQUESTED_FRAME_RATE_CATEGORY_DEFAULT

    /** Announces [view] as a radio button that is [checked]. */
    @JvmStatic
    fun setRadioSemantics(view: View, checked: Boolean) {
        view.accessibilityDelegate =
            object : View.AccessibilityDelegate() {
                override fun onInitializeAccessibilityNodeInfo(
                    host: View,
                    info: AccessibilityNodeInfo,
                ) {
                    super.onInitializeAccessibilityNodeInfo(host, info)
                    info.className = RadioButton::class.java.name
                    info.isCheckable = true
                    info.setChecked(
                        if (checked) AccessibilityNodeInfo.CHECKED_STATE_TRUE
                        else AccessibilityNodeInfo.CHECKED_STATE_FALSE
                    )
                }
            }
    }
}
