/*
 * SPDX-FileCopyrightText: PixelExperience-Reborn
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.deviceinfo.batteryinfo;

import android.content.Context;
import android.content.Intent;
import android.os.BatteryManager;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.android.settings.R;

/** The health of the battery as the health HAL reports it: good, overheat, cold and so on. */
public class BatteryHealthPreferenceController extends BatteryInfoLivePreferenceController {

    public BatteryHealthPreferenceController(Context context, String preferenceKey) {
        super(context, preferenceKey);
    }

    @Nullable
    @Override
    protected CharSequence getValue(@NonNull Intent batteryIntent) {
        final int text;
        switch (batteryIntent.getIntExtra(BatteryManager.EXTRA_HEALTH,
                BatteryManager.BATTERY_HEALTH_UNKNOWN)) {
            case BatteryManager.BATTERY_HEALTH_GOOD:
                text = R.string.pe_battery_info_health_good;
                break;
            case BatteryManager.BATTERY_HEALTH_OVERHEAT:
                text = R.string.pe_battery_info_health_overheat;
                break;
            case BatteryManager.BATTERY_HEALTH_DEAD:
                text = R.string.pe_battery_info_health_dead;
                break;
            case BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE:
                text = R.string.pe_battery_info_health_over_voltage;
                break;
            case BatteryManager.BATTERY_HEALTH_UNSPECIFIED_FAILURE:
                text = R.string.pe_battery_info_health_failure;
                break;
            case BatteryManager.BATTERY_HEALTH_COLD:
                text = R.string.pe_battery_info_health_cold;
                break;
            default:
                // BATTERY_HEALTH_UNKNOWN: the driver does not know it.
                return null;
        }
        return mContext.getText(text);
    }
}
