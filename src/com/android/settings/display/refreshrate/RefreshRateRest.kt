/*
 * SPDX-FileCopyrightText: PixelExperience-Reborn
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.display.refreshrate

import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.ViewTreeObserver

/**
 * Tells a screen that moves all the time when it may ask for the lowest rate of the mode. Such a
 * screen never becomes idle, so the display cannot lower the rate by itself.
 *
 * [request] gets the lowest rate once nobody has touched or scrolled the screen for [HOLD_MS], the
 * time the display needs on a still screen, and 0 as soon as somebody does. Without that pause the
 * rate would drop with the finger still over the screen, or in the middle of a fling.
 */
class RefreshRateRest(private val request: (Int) -> Unit) :
    ViewTreeObserver.OnScrollChangedListener {

    private val handler = Handler(Looper.getMainLooper())
    private val rest = Runnable {
        resting = true
        request(lowest)
    }
    private var view: View? = null
    private var resting = false

    /** The lowest rate of the selected mode. */
    var lowest = 0
        set(value) {
            if (value == field) return
            field = value
            hold()
        }

    /** Watches the window of [target] until [stop]. */
    fun start(target: View) {
        if (view != null) return
        view = target
        target.viewTreeObserver.addOnScrollChangedListener(this)
        hold()
    }

    fun stop() {
        val target = view ?: return
        target.viewTreeObserver.removeOnScrollChangedListener(this)
        handler.removeCallbacks(rest)
        release()
        view = null
    }

    /** The display went up to [rate]: with the request in place only a touch does that. */
    fun onRateChanged(rate: Int) {
        if (rate > lowest) hold()
    }

    override fun onScrollChanged() = hold()

    private fun hold() {
        if (view == null) return
        release()
        handler.removeCallbacks(rest)
        handler.postDelayed(rest, HOLD_MS)
    }

    private fun release() {
        if (!resting) return
        resting = false
        request(0)
    }

    companion object {
        const val HOLD_MS = 1100L
    }
}
