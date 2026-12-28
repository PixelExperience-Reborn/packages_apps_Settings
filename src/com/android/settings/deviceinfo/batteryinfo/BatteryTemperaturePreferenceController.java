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
import androidx.core.text.util.LocalePreferences;

import java.util.Locale;

/**
 * The temperature of the battery, in the temperature unit of the regional preferences of the
 * user (Celsius, Fahrenheit or Kelvin), written the way the language writes it.
 */
public class BatteryTemperaturePreferenceController extends BatteryInfoLivePreferenceController {

    public BatteryTemperaturePreferenceController(Context context, String preferenceKey) {
        super(context, preferenceKey);
    }

    @Nullable
    @Override
    protected CharSequence getValue(@NonNull Intent batteryIntent) {
        // Tenths of a degree Celsius; a broadcast without a temperature has no such extra.
        if (!batteryIntent.hasExtra(BatteryManager.EXTRA_TEMPERATURE)) {
            return null;
        }
        final double celsius = batteryIntent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0)
                / 10.0;
        final double value;
        final MeasureUnit unit;
        switch (LocalePreferences.getTemperatureUnit()) {
            case LocalePreferences.TemperatureUnit.FAHRENHEIT:
                value = celsius * 9 / 5 + 32;
                unit = MeasureUnit.FAHRENHEIT;
                break;
            case LocalePreferences.TemperatureUnit.KELVIN:
                value = celsius + 273.15;
                unit = MeasureUnit.KELVIN;
                break;
            default:
                value = celsius;
                unit = MeasureUnit.CELSIUS;
                break;
        }
        final Locale locale = mContext.getResources().getConfiguration().getLocales().get(0);
        final NumberFormat number = NumberFormat.getInstance(locale);
        number.setMinimumFractionDigits(1);
        number.setMaximumFractionDigits(1);
        return MeasureFormat.getInstance(locale, MeasureFormat.FormatWidth.SHORT, number)
                .format(new Measure(value, unit));
    }
}
