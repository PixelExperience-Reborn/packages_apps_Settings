/*
 * SPDX-FileCopyrightText: PixelExperience-Reborn
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.display.refreshrate

import android.content.Context
import android.os.SystemProperties
import android.util.Log
import com.android.settings.R

/**
 * High touch polling rate. Settings stores the choice in [PROPERTY]; a service of the device
 * applies it to the touchscreen at boot, when it changes and whenever the touch controller comes
 * back from sleep. Devices with such a service set config_pe_supportsHighTouchPollingRate.
 */
object TouchPollingRate {
    /** 1: high polling rate; 0 or unset: the standard rate of the touchscreen. */
    const val PROPERTY = "persist.sys.pe.touch_high_polling_rate"

    private const val TAG = "TouchPollingRate"

    fun isSupported(context: Context): Boolean =
        context.resources.getBoolean(R.bool.config_pe_supportsHighTouchPollingRate)

    fun isHigh(): Boolean = SystemProperties.getBoolean(PROPERTY, false)

    /** Stores the choice; returns whether it was stored. */
    fun setHigh(high: Boolean): Boolean =
        try {
            SystemProperties.set(PROPERTY, if (high) "1" else "0")
            true
        } catch (e: RuntimeException) {
            Log.e(TAG, "Cannot store the touch polling rate", e)
            false
        }
}
