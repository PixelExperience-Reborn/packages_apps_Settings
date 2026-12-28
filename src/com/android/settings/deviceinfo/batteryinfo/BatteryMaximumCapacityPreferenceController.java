/*
 * SPDX-FileCopyrightText: PixelExperience-Reborn
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.deviceinfo.batteryinfo;

import android.content.Context;

import com.android.settings.R;
import com.android.settings.core.BasePreferenceController;

/**
 * What the battery holds when full today, in mAh and in percent of the design capacity, such
 * as "4,585 mAh (91%)"; see {@link BatteryCapacity}.
 */
public class BatteryMaximumCapacityPreferenceController extends BasePreferenceController {

    public BatteryMaximumCapacityPreferenceController(Context context, String preferenceKey) {
        super(context, preferenceKey);
    }

    @Override
    public int getAvailabilityStatus() {
        return AVAILABLE;
    }

    @Override
    public CharSequence getSummary() {
        final BatteryCapacity capacity = BatteryCapacity.read(mContext);
        final CharSequence mah = BatteryCapacity.formatMah(mContext, capacity.getMaximumMah());
        final int percent = capacity.getMaximumPercent();
        if (mah == null || percent == BatteryCapacity.UNKNOWN) {
            return mContext.getText(R.string.battery_cycle_count_not_available);
        }
        return mContext.getString(R.string.pe_battery_info_capacity_with_percent, mah,
                BatteryCapacity.formatPercent(mContext, percent));
    }
}
