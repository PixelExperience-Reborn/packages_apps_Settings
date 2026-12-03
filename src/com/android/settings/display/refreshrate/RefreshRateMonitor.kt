/*
 * SPDX-FileCopyrightText: PixelExperience-Reborn
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.display.refreshrate

import android.content.Context
import android.hardware.display.DisplayManager
import android.os.Handler
import android.os.Looper
import android.view.Display
import kotlin.math.roundToInt

/**
 * Reports the frame rate the default display runs at now. DisplayManager sends refresh rate
 * changes only to listeners that subscribe to [DisplayManager.EVENT_TYPE_DISPLAY_REFRESH_RATE].
 */
class RefreshRateMonitor(context: Context, private val onRateChanged: (Int) -> Unit) :
    DisplayManager.DisplayListener {

    private val displayManager = context.getSystemService(DisplayManager::class.java)
    private val handler = Handler(Looper.getMainLooper())
    private var listening = false

    /** Rounded Hz of the default display, 0 when it is not known. */
    var rate: Int = 0
        private set

    fun start() {
        if (listening || displayManager == null) return
        listening = true
        displayManager.registerDisplayListener(
            this,
            handler,
            DisplayManager.EVENT_TYPE_DISPLAY_CHANGED or
                DisplayManager.EVENT_TYPE_DISPLAY_REFRESH_RATE,
        )
        update(force = true)
    }

    fun stop() {
        if (!listening) return
        listening = false
        displayManager?.unregisterDisplayListener(this)
    }

    /** Reads the rate again; for callers that sample it on their own clock. */
    fun read(): Int {
        update(force = false)
        return rate
    }

    override fun onDisplayAdded(displayId: Int) {}

    override fun onDisplayRemoved(displayId: Int) {}

    override fun onDisplayChanged(displayId: Int) {
        if (displayId == Display.DEFAULT_DISPLAY) update(force = false)
    }

    private fun update(force: Boolean) {
        val display = displayManager?.getDisplay(Display.DEFAULT_DISPLAY) ?: return
        val now = display.refreshRate.roundToInt()
        if (now <= 0) return
        if (force || now != rate) {
            rate = now
            onRateChanged(now)
        }
    }
}
