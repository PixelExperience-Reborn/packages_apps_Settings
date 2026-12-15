/*
 * SPDX-FileCopyrightText: PixelExperience-Reborn
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.display.refreshrate

import android.content.Context
import android.os.SystemProperties
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TouchPollingRateTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    @After
    fun tearDown() {
        SystemProperties.set(TouchPollingRate.PROPERTY, "")
    }

    @Test
    fun notOfferedWithoutDeviceSupport() {
        assertThat(TouchPollingRate.isSupported(context)).isFalse()
    }

    @Test
    fun unset_standardRate() {
        assertThat(TouchPollingRate.isHigh()).isFalse()
    }

    @Test
    fun setHigh_storesTheChoiceForTheDevice() {
        assertThat(TouchPollingRate.setHigh(true)).isTrue()
        assertThat(SystemProperties.get(TouchPollingRate.PROPERTY)).isEqualTo("1")
        assertThat(TouchPollingRate.isHigh()).isTrue()

        assertThat(TouchPollingRate.setHigh(false)).isTrue()
        assertThat(SystemProperties.get(TouchPollingRate.PROPERTY)).isEqualTo("0")
        assertThat(TouchPollingRate.isHigh()).isFalse()
    }
}
