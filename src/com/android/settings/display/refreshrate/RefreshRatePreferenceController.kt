/*
 * SPDX-FileCopyrightText: PixelExperience-Reborn
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.display.refreshrate

import android.content.Context
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.preference.Preference
import androidx.preference.PreferenceScreen
import com.android.settings.R
import com.android.settings.core.BasePreferenceController
import com.android.settingslib.core.lifecycle.LifecycleObserver
import com.android.settingslib.core.lifecycle.events.OnStart
import com.android.settingslib.core.lifecycle.events.OnStop

/**
 * "Refresh rate" in Display settings, in place of the "Smooth display" switch: the selected mode
 * as the summary and the rate the display runs at now in a badge.
 */
class RefreshRatePreferenceController(context: Context, key: String) :
    BasePreferenceController(context, key), LifecycleObserver, OnStart, OnStop {

    private val modes: RefreshRateModes by lazy { RefreshRateModes.create(mContext) }
    private val handler = Handler(Looper.getMainLooper())
    private var preference: Preference? = null
    private val monitor =
        RefreshRateMonitor(context) { rate ->
            (preference as? RefreshRatePreference)?.setLiveRate(rate)
        }
    private val settingsObserver =
        object : ContentObserver(handler) {
            override fun onChange(selfChange: Boolean) {
                preference?.let { updateState(it) }
            }
        }

    override fun getAvailabilityStatus(): Int =
        if (
            mContext.resources.getBoolean(R.bool.config_show_smooth_display) &&
                modes.isSupported
        ) {
            AVAILABLE
        } else {
            UNSUPPORTED_ON_DEVICE
        }

    override fun displayPreference(screen: PreferenceScreen) {
        super.displayPreference(screen)
        preference = screen.findPreference(preferenceKey)
    }

    override fun updateState(preference: Preference) {
        super.updateState(preference)
        if (modes.isSupported) {
            (preference as? RefreshRatePreference)?.setLowestRate(modes.current().min)
        }
    }

    override fun getSummary(): CharSequence {
        if (!modes.isSupported) return ""
        val mode = modes.current()
        return if (mode.isFixed) {
            mContext.getString(R.string.pe_refresh_rate_summary_fixed, mode.max)
        } else {
            mContext.getString(R.string.pe_refresh_rate_summary_adaptive, mode.min, mode.max)
        }
    }

    override fun onStart() {
        if (!isAvailable) return
        val resolver = mContext.contentResolver
        resolver.registerContentObserver(
            Settings.System.getUriFor(Settings.System.MIN_REFRESH_RATE),
            false,
            settingsObserver,
        )
        resolver.registerContentObserver(
            Settings.System.getUriFor(Settings.System.PEAK_REFRESH_RATE),
            false,
            settingsObserver,
        )
        monitor.start()
    }

    override fun onStop() {
        monitor.stop()
        mContext.contentResolver.unregisterContentObserver(settingsObserver)
    }

    override fun getSliceHighlightMenuRes() = R.string.menu_key_display
}
