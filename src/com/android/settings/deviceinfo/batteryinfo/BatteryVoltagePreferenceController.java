/*
 * SPDX-FileCopyrightText: PixelExperience-Reborn
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.deviceinfo.batteryinfo;

import android.content.Context;
import android.content.Intent;
import android.icu.text.MeasureFormat;
import android.icu.text.NumberFormat;
import android.icu.util.Measure;
import android.icu.util.MeasureUnit;
import android.os.BatteryManager;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.Locale;

/** The voltage of the battery in volts, written the way the language writes it. */
public class BatteryVoltagePreferenceController extends BatteryInfoLivePreferenceController {

    public BatteryVoltagePreferenceController(Context context, String preferenceKey) {
        super(context, preferenceKey);
    }

    @Nullable
    @Override
    protected CharSequence getValue(@NonNull Intent batteryIntent) {
        final int millivolts = batteryIntent.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0);
        if (millivolts <= 0) {
            return null;
        }
        final Locale locale = mContext.getResources().getConfiguration().getLocales().get(0);
        final NumberFormat number = NumberFormat.getInstance(locale);
        number.setMinimumFractionDigits(3);
        number.setMaximumFractionDigits(3);
        return MeasureFormat.getInstance(locale, MeasureFormat.FormatWidth.SHORT, number)
                .format(new Measure(millivolts / 1000.0, MeasureUnit.VOLT));
    }
}
