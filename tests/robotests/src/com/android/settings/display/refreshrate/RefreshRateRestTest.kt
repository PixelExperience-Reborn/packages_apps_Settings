/*
 * SPDX-FileCopyrightText: PixelExperience-Reborn
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.display.refreshrate

import android.app.Activity
import android.os.Looper
import android.view.View
import com.google.common.truth.Truth.assertThat
import java.time.Duration
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
class RefreshRateRestTest {

    private val requests = mutableListOf<Int>()
    private val rest = RefreshRateRest { requests += it }
    private lateinit var view: View

    @Before
    fun setUp() {
        val activity = Robolectric.buildActivity(Activity::class.java).setup().get()
        view = View(activity)
        activity.setContentView(view)
        idle(0)
        rest.lowest = 60
    }

    @Test
    fun start_asksForTheLowestRateAfterThePause() {
        rest.start(view)
        idle(HOLD - 10)
        assertThat(requests).isEmpty()

        idle(20)
        assertThat(requests).containsExactly(60)
    }

    @Test
    fun touchRaisesTheRate_waitsForThePauseAgain() {
        restAtLowestRate()

        rest.onRateChanged(120)
        assertThat(requests).containsExactly(0)

        idle(HOLD - 10)
        assertThat(requests).containsExactly(0)

        idle(20)
        assertThat(requests).containsExactly(0, 60).inOrder()
    }

    @Test
    fun scrolling_keepsTheRequestAway() {
        restAtLowestRate()

        repeat(30) {
            view.viewTreeObserver.dispatchOnScrollChanged()
            idle(100)
        }
        assertThat(requests).containsExactly(0)

        idle(HOLD)
        assertThat(requests).containsExactly(0, 60).inOrder()
    }

    @Test
    fun loweredRate_changesNothing() {
        restAtLowestRate()

        rest.onRateChanged(60)
        idle(HOLD * 2)

        assertThat(requests).isEmpty()
    }

    @Test
    fun anotherMode_asksForItsLowestRate() {
        restAtLowestRate()

        rest.lowest = 90
        idle(HOLD + 10)

        assertThat(requests).containsExactly(0, 90).inOrder()
    }

    @Test
    fun stop_takesTheRequestBackForGood() {
        restAtLowestRate()

        rest.stop()
        rest.onRateChanged(120)
        view.viewTreeObserver.dispatchOnScrollChanged()
        idle(HOLD * 2)

        assertThat(requests).containsExactly(0)
    }

    private fun restAtLowestRate() {
        rest.start(view)
        idle(HOLD + 10)
        assertThat(requests).containsExactly(60)
        requests.clear()
    }

    private fun idle(millis: Long) {
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(millis))
    }

    private companion object {
        const val HOLD = RefreshRateRest.HOLD_MS
    }
}
