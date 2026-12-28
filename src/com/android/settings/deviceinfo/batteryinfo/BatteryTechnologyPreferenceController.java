/*
 * SPDX-FileCopyrightText: PixelExperience-Reborn
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.deviceinfo.batteryinfo;

import android.content.Context;
import android.content.Intent;
import android.os.BatteryManager;
import android.text.TextUtils;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

/**
 * The chemistry of the battery, such as Li-poly, as the charger driver names it. It is a
 * technical name and is shown as it is, in every language.
 */
public class BatteryTechnologyPreferenceController extends BatteryInfoLivePreferenceController {

    public BatteryTechnologyPreferenceController(Context context, String preferenceKey) {
        super(context, preferenceKey);
    }

    @Nullable
    @Override
    protected CharSequence getValue(@NonNull Intent batteryIntent) {
        final String technology = batteryIntent.getStringExtra(BatteryManager.EXTRA_TECHNOLOGY);
        return TextUtils.isEmpty(technology) ? null : technology.trim();
    }
}
