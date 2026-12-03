/*
 * SPDX-FileCopyrightText: PixelExperience-Reborn
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.display.refreshrate

import android.view.View
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.RadioButton

/** Small helpers shared by the refresh rate screen and its entry in Display settings. */
object RefreshRateViews {

    /**
     * Asks for the low frame rate category. Views that redraw, move or resize because the refresh
     * rate changed would otherwise vote for a boost and keep the display at its peak rate.
     */
    @JvmStatic
    fun requestLowFrameRate(view: View) {
        if (android.view.flags.Flags.toolkitSetFrameRateReadOnly()) {
            view.setRequestedFrameRate(View.REQUESTED_FRAME_RATE_CATEGORY_LOW)
        }
    }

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
