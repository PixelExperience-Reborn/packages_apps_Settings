/*
 * SPDX-FileCopyrightText: PixelExperience-Reborn
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.display.refreshrate

import android.content.Context
import android.provider.Settings
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RefreshRateModesTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val rates = intArrayOf(60, 90, 120)

    @Test
    fun adaptiveModes_fullRangeFirst() {
        assertThat(RefreshRateModes.adaptiveModes(rates))
            .containsExactly(
                RefreshRateMode(60, 120),
                RefreshRateMode(60, 90),
                RefreshRateMode(90, 120),
            )
            .inOrder()
    }

    @Test
    fun adaptiveModes_singleRate_none() {
        assertThat(RefreshRateModes.adaptiveModes(intArrayOf(60))).isEmpty()
    }

    @Test
    fun everyMode_readsBackAsWritten() {
        val all = RefreshRateModes.adaptiveModes(rates) + rates.map { RefreshRateMode(it, it) }
        for (mode in all) {
            val (min, peak) = RefreshRateModes.settingsValues(rates, mode)
            assertThat(RefreshRateModes.resolve(rates, min, peak)).isEqualTo(mode)
        }
    }

    @Test
    fun settingsValues_lowestIsNoLimit_highestIsInfinity() {
        assertThat(RefreshRateModes.settingsValues(rates, RefreshRateMode(60, 120)))
            .isEqualTo(0f to Float.POSITIVE_INFINITY)
        assertThat(RefreshRateModes.settingsValues(rates, RefreshRateMode(90, 90)))
            .isEqualTo(90f to 90f)
        assertThat(RefreshRateModes.settingsValues(rates, RefreshRateMode(60, 60)))
            .isEqualTo(0f to 60f)
    }

    @Test
    fun resolve_valuesOfTheOldSwitches() {
        // Smooth display on / off.
        assertThat(RefreshRateModes.resolve(rates, 0f, Float.POSITIVE_INFINITY))
            .isEqualTo(RefreshRateMode(60, 120))
        assertThat(RefreshRateModes.resolve(rates, 0f, 60f)).isEqualTo(RefreshRateMode(60, 60))
        // Force peak refresh rate in developer options.
        assertThat(RefreshRateModes.resolve(rates, Float.POSITIVE_INFINITY, 60f))
            .isEqualTo(RefreshRateMode(120, 120))
    }

    @Test
    fun resolve_followsDisplayModeDirector() {
        // The physical rate is capped at max(min, peak), the render rate is at least min.
        assertThat(RefreshRateModes.resolve(rates, 0f, 100f)).isEqualTo(RefreshRateMode(60, 90))
        assertThat(RefreshRateModes.resolve(rates, 75f, Float.POSITIVE_INFINITY))
            .isEqualTo(RefreshRateMode(90, 120))
        assertThat(RefreshRateModes.resolve(rates, 0f, 0f)).isEqualTo(RefreshRateMode(60, 120))
        assertThat(RefreshRateModes.resolve(rates, 59.94f, 90.01f))
            .isEqualTo(RefreshRateMode(60, 90))
    }

    @Test
    fun apply_writesBothSettings() {
        val modes = RefreshRateModes(context, rates)

        modes.apply(RefreshRateMode(90, 90))

        val resolver = context.contentResolver
        assertThat(Settings.System.getFloat(resolver, Settings.System.MIN_REFRESH_RATE, -1f))
            .isEqualTo(90f)
        assertThat(Settings.System.getFloat(resolver, Settings.System.PEAK_REFRESH_RATE, -1f))
            .isEqualTo(90f)
        assertThat(modes.current()).isEqualTo(RefreshRateMode(90, 90))
    }

    @Test
    fun historyLevels() {
        assertThat(RefreshRateHistoryView.level(120, rates)).isEqualTo(1f)
        assertThat(RefreshRateHistoryView.level(90, rates)).isEqualTo(0.65f)
        assertThat(RefreshRateHistoryView.level(60, rates)).isEqualTo(0.35f)
    }
}
