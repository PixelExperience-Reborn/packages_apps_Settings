/*
 * SPDX-FileCopyrightText: PixelExperience-Reborn
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.display.refreshrate

import android.content.Context
import android.hardware.display.DisplayManager
import android.provider.DeviceConfig
import android.provider.Settings
import android.view.Display
import kotlin.math.roundToInt

/**
 * A refresh rate mode of the built-in display: the panel runs at [max] while the content moves
 * and drops to [min] when it is still. [min] == [max] is a fixed rate.
 */
data class RefreshRateMode(val min: Int, val max: Int) {
    val isFixed: Boolean
        get() = min == max
}

/**
 * Reads and writes the refresh rate mode through the two settings that
 * DisplayModeDirector turns into votes:
 * - [Settings.System.PEAK_REFRESH_RATE]: physical and render rates up to max(min, peak);
 * - [Settings.System.MIN_REFRESH_RATE]: render rate of at least min.
 *
 * Infinity means the highest rate of the display and a minimum of 0 sets no lower limit, the
 * same values that "Smooth display" and "Force peak refresh rate" wrote.
 */
class RefreshRateModes(private val context: Context, val rates: IntArray) {

    val lowest: Int
        get() = rates.first()

    val highest: Int
        get() = rates.last()

    /** True when the display has more than one refresh rate to choose from. */
    val isSupported: Boolean
        get() = rates.size > 1

    /** Ranges that touch the lowest or the highest rate; the full range goes first. */
    val adaptiveModes: List<RefreshRateMode>
        get() = adaptiveModes(rates)

    val fixedModes: List<RefreshRateMode>
        get() = rates.map { RefreshRateMode(it, it) }

    /** The mode that DisplayModeDirector enforces for the current settings. */
    fun current(): RefreshRateMode {
        val resolver = context.contentResolver
        val min = Settings.System.getFloat(resolver, Settings.System.MIN_REFRESH_RATE, 0f)
        val peak =
            Settings.System.getFloat(
                resolver,
                Settings.System.PEAK_REFRESH_RATE,
                defaultPeakRefreshRate(),
            )
        return resolve(rates, min, peak)
    }

    fun apply(mode: RefreshRateMode) {
        val resolver = context.contentResolver
        val (min, peak) = settingsValues(rates, mode)
        Settings.System.putFloat(resolver, Settings.System.MIN_REFRESH_RATE, min)
        Settings.System.putFloat(resolver, Settings.System.PEAK_REFRESH_RATE, peak)
    }

    private fun defaultPeakRefreshRate(): Float {
        val fromDeviceConfig =
            DeviceConfig.getFloat(
                DeviceConfig.NAMESPACE_DISPLAY_MANAGER,
                DisplayManager.DeviceConfig.KEY_PEAK_REFRESH_RATE_DEFAULT,
                -1f,
            )
        if (fromDeviceConfig != -1f) return fromDeviceConfig
        return context.resources
            .getInteger(com.android.internal.R.integer.config_defaultPeakRefreshRate)
            .toFloat()
    }

    companion object {
        /** Rates closer than this are one rate (59.94 and 60). */
        private const val SAME_RATE_HZ = 0.5f

        /** Refresh rates of the default display at its current resolution, ascending. */
        @JvmStatic
        fun create(context: Context): RefreshRateModes {
            val display =
                context
                    .getSystemService(DisplayManager::class.java)
                    ?.getDisplay(Display.DEFAULT_DISPLAY)
            return RefreshRateModes(context, supportedRates(display))
        }

        @JvmStatic
        fun supportedRates(display: Display?): IntArray {
            if (display == null) return IntArray(0)
            val active = display.mode
            val modes = display.supportedModes
            val sameSize =
                modes.filter {
                    it.physicalWidth == active.physicalWidth &&
                        it.physicalHeight == active.physicalHeight
                }
            return (sameSize.ifEmpty { modes.toList() })
                .map { it.refreshRate.roundToInt() }
                .filter { it > 0 }
                .distinct()
                .sorted()
                .toIntArray()
        }

        @JvmStatic
        fun adaptiveModes(rates: IntArray): List<RefreshRateMode> {
            if (rates.size < 2) return emptyList()
            val lowest = rates.first()
            val highest = rates.last()
            val ranges = mutableListOf(RefreshRateMode(lowest, highest))
            for (i in rates.size - 2 downTo 1) ranges += RefreshRateMode(lowest, rates[i])
            for (i in 1 until rates.size - 1) ranges += RefreshRateMode(rates[i], highest)
            return ranges
        }

        /**
         * The mode DisplayModeDirector applies for [min] and [peak]: the physical rate is capped
         * at max(min, peak) and the render rate is at least min.
         */
        @JvmStatic
        fun resolve(rates: IntArray, min: Float, peak: Float): RefreshRateMode {
            if (rates.isEmpty()) return RefreshRateMode(0, 0)
            val lowest = rates.first()
            val highest = rates.last()
            val effectiveMin =
                when {
                    min.isNaN() || min <= lowest + SAME_RATE_HZ -> lowest
                    min.isInfinite() -> highest
                    else -> rates.firstOrNull { it + SAME_RATE_HZ >= min } ?: highest
                }
            val effectivePeak =
                when {
                    peak.isNaN() || peak.isInfinite() || peak <= 0f -> highest
                    else -> rates.lastOrNull { it - SAME_RATE_HZ <= peak } ?: lowest
                }
            return RefreshRateMode(effectiveMin, maxOf(effectiveMin, effectivePeak))
        }

        /** MIN_REFRESH_RATE and PEAK_REFRESH_RATE for [mode]. */
        @JvmStatic
        fun settingsValues(rates: IntArray, mode: RefreshRateMode): Pair<Float, Float> {
            val lowest = rates.first()
            val highest = rates.last()
            val min = if (mode.min <= lowest) 0f else mode.min.toFloat()
            val peak = if (mode.max >= highest) Float.POSITIVE_INFINITY else mode.max.toFloat()
            return min to peak
        }
    }
}
