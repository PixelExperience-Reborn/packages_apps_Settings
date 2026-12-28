/*
 * SPDX-FileCopyrightText: PixelExperience-Reborn
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.deviceinfo.batteryinfo;

import android.content.Context;

import com.android.settings.R;
import com.android.settings.core.BasePreferenceController;

/** The design capacity of the battery as the charger driver reports it; see BatteryCapacity. */
public class BatteryDesignCapacityPreferenceController extends BasePreferenceController {

    public BatteryDesignCapacityPreferenceController(Context context, String preferenceKey) {
        super(context, preferenceKey);
    }

    @Override
    public int getAvailabilityStatus() {
        return AVAILABLE;
    }

    @Override
    public CharSequence getSummary() {
        final CharSequence mah = BatteryCapacity.formatMah(mContext,
                BatteryCapacity.read(mContext).getDesignMah());
        return mah != null ? mah : mContext.getText(R.string.battery_cycle_count_not_available);
    }
}
