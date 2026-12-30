/*
 * SPDX-FileCopyrightText: PixelExperience-Reborn
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.system.batteryicon;

import static com.google.common.truth.Truth.assertThat;

import android.content.ContentResolver;
import android.content.Context;
import android.graphics.drawable.Drawable;
import android.provider.Settings;

import androidx.test.core.app.ApplicationProvider;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

@RunWith(RobolectricTestRunner.class)
public class PeBatteryIconTest {
    private static final String STYLE = "pe_battery_icon_style";
    private static final String PERCENT_BESIDE = "pe_battery_percent_beside_icon";

    private final Context mContext = ApplicationProvider.getApplicationContext();
    private final ContentResolver mResolver = mContext.getContentResolver();

    private void setShowPercent(boolean show) {
        Settings.System.putInt(mResolver, Settings.System.SHOW_BATTERY_PERCENT, show ? 1 : 0);
    }

    private int showPercent() {
        return Settings.System.getInt(mResolver, Settings.System.SHOW_BATTERY_PERCENT, -1);
    }

    @Test
    public void nothingChosen_isTheBatteryOfTheSystem() {
        assertThat(PeBatteryIcon.style(mContext)).isEqualTo(PeBatteryIcon.STYLE_BATTERY);
    }

    @Test
    public void percentageSwitchOfTheUser_isKept() {
        setShowPercent(true);
        assertThat(PeBatteryIcon.percent(mContext)).isEqualTo(PeBatteryIcon.PERCENT_INSIDE);

        setShowPercent(false);
        assertThat(PeBatteryIcon.percent(mContext)).isEqualTo(PeBatteryIcon.PERCENT_NONE);
    }

    @Test
    public void unknownStyle_isTheBattery() {
        Settings.Secure.putInt(mResolver, STYLE, 7);
        assertThat(PeBatteryIcon.style(mContext)).isEqualTo(PeBatteryIcon.STYLE_BATTERY);
    }

    @Test
    public void setPercent_isReadBack() {
        for (int percent : new int[] {PeBatteryIcon.PERCENT_BESIDE, PeBatteryIcon.PERCENT_NONE,
                PeBatteryIcon.PERCENT_INSIDE, PeBatteryIcon.PERCENT_BESIDE,
                PeBatteryIcon.PERCENT_INSIDE}) {
            PeBatteryIcon.setPercent(mContext, percent);
            assertThat(PeBatteryIcon.percent(mContext)).isEqualTo(percent);
            assertThat(showPercent()).isEqualTo(percent == PeBatteryIcon.PERCENT_NONE ? 0 : 1);
        }
    }

    @Test
    public void setPercentBeside_writesBothSettings() {
        PeBatteryIcon.setPercent(mContext, PeBatteryIcon.PERCENT_BESIDE);

        assertThat(Settings.Secure.getInt(mResolver, PERCENT_BESIDE, 0)).isEqualTo(1);
        assertThat(showPercent()).isEqualTo(1);
    }

    @Test
    public void setStyle_doesNotTouchThePercentage() {
        PeBatteryIcon.setPercent(mContext, PeBatteryIcon.PERCENT_BESIDE);
        PeBatteryIcon.setStyle(mContext, PeBatteryIcon.STYLE_PERCENT_ONLY);
        PeBatteryIcon.setStyle(mContext, PeBatteryIcon.STYLE_RING);

        assertThat(PeBatteryIcon.style(mContext)).isEqualTo(PeBatteryIcon.STYLE_RING);
        assertThat(PeBatteryIcon.percent(mContext)).isEqualTo(PeBatteryIcon.PERCENT_BESIDE);
    }

    @Test
    public void summary_percentOnly_isTheStyleAlone() {
        PeBatteryIcon.setStyle(mContext, PeBatteryIcon.STYLE_PERCENT_ONLY);
        assertThat(PeBatteryIcon.summary(mContext).toString()).isEqualTo(
                mContext.getString(PeBatteryIcon.styleLabel(PeBatteryIcon.STYLE_PERCENT_ONLY)));
    }

    /** What SystemUI does as well: a mark or digits make the icon wider, never higher. */
    @Test
    public void everyLook_isAsHighAsTheBattery() {
        final int height = icon(PeBatteryIcon.STYLE_BATTERY, PeBatteryIcon.PERCENT_NONE,
                PeBatteryIconDrawable.STATE_NORMAL).getIntrinsicHeight();
        for (int style = 0; style <= PeBatteryIcon.STYLE_PERCENT_ONLY; style++) {
            for (int percent = 0; percent <= PeBatteryIcon.PERCENT_BESIDE; percent++) {
                final Drawable normal = icon(style, percent, PeBatteryIconDrawable.STATE_NORMAL);
                final Drawable charging =
                        icon(style, percent, PeBatteryIconDrawable.STATE_CHARGING);
                assertThat(normal.getIntrinsicHeight()).isEqualTo(height);
                assertThat(charging.getIntrinsicHeight()).isEqualTo(height);
                assertThat(charging.getIntrinsicWidth())
                        .isGreaterThan(normal.getIntrinsicWidth());
            }
        }
    }

    private Drawable icon(int style, int percent, int state) {
        return new PeBatteryIconDrawable(mContext, style, percent, state,
                PeBatteryIconDrawable.SAMPLE_LEVEL, 130f, false /* light */);
    }
}
