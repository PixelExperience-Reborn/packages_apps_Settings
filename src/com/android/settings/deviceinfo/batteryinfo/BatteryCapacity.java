/*
 * SPDX-FileCopyrightText: PixelExperience-Reborn
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.deviceinfo.batteryinfo;

import android.content.Context;
import android.icu.text.NumberFormat;
import android.os.BatteryManager;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.VisibleForTesting;

import com.android.internal.os.PowerProfile;
import com.android.settings.R;

import java.util.Locale;

/**
 * The design and the maximum capacity of the battery for Battery information.
 *
 * <p>The design capacity is the rated capacity of the battery from the power profile of the
 * device (battery.capacity), as battery stats and the Android version screen take it: 5160 mAh
 * for POCO F5 Pro, 5500 mAh for Redmi K60. The charger driver cannot give it as people know it:
 * the battery of mondrian has two cells in series (the driver reads the voltage of each), and the
 * charge that flows through both is what the driver counts, so its full charge is about half of
 * the rated capacity (2644000 uAh in a system_server heap dump of a POCO F5 Pro).
 *
 * <p>How much of it is left comes from the gauge: its full charge capacity against its design
 * capacity, both in the same terms, as the health HAL reports them. The maximum capacity is that
 * share of the rated capacity. A device without a rated capacity in its power profile gets the
 * two capacities of the gauge as they are.
 */
final class BatteryCapacity {

    /** Unknown capacity or share. */
    static final int UNKNOWN = -1;

    /** A rated capacity below this is the placeholder of the framework power profile. */
    private static final int MIN_RATED_MAH = 100;

    private final int mRatedMah;
    private final long mFullUah;
    private final long mDesignUah;

    @VisibleForTesting
    BatteryCapacity(int ratedMah, long fullUah, long designUah) {
        mRatedMah = ratedMah;
        mFullUah = fullUah;
        mDesignUah = designUah;
    }

    /** Reads the capacities from the power profile and the battery service. */
    @NonNull
    static BatteryCapacity read(@NonNull Context context) {
        final BatteryManager batteryManager = context.getSystemService(BatteryManager.class);
        long fullUah = UNKNOWN;
        long designUah = UNKNOWN;
        if (batteryManager != null) {
            fullUah = batteryManager.getLongProperty(
                    BatteryManager.BATTERY_PROPERTY_FULL_CHARGE_UAH);
            designUah = batteryManager.getLongProperty(
                    BatteryManager.BATTERY_PROPERTY_FULL_CHARGE_DESIGN_UAH);
        }
        // The power profile of the framework says 2 mAh for a device that did not set it.
        final double rated = new PowerProfile(context).getBatteryCapacity();
        return new BatteryCapacity(rated >= MIN_RATED_MAH ? (int) Math.round(rated) : UNKNOWN,
                fullUah, designUah);
    }

    /** The design capacity in mAh, or {@link #UNKNOWN}. */
    int getDesignMah() {
        if (mRatedMah > 0) {
            return mRatedMah;
        }
        return mDesignUah > 0 ? (int) Math.round(mDesignUah / 1000.0) : UNKNOWN;
    }

    /** What the battery holds when full, in percent of the design capacity, or UNKNOWN. */
    int getMaximumPercent() {
        if (mFullUah <= 0 || mDesignUah <= 0) {
            return UNKNOWN;
        }
        return (int) Math.round(mFullUah * 100.0 / mDesignUah);
    }

    /** What the battery holds when full, in mAh, or {@link #UNKNOWN}. */
    int getMaximumMah() {
        if (mFullUah <= 0 || mDesignUah <= 0) {
            return UNKNOWN;
        }
        if (mRatedMah > 0) {
            return (int) Math.round(mRatedMah * (double) mFullUah / mDesignUah);
        }
        return (int) Math.round(mFullUah / 1000.0);
    }

    /** A capacity in mAh as the language writes it, or null for {@link #UNKNOWN}. */
    @Nullable
    static CharSequence formatMah(@NonNull Context context, int mah) {
        if (mah <= 0) {
            return null;
        }
        final Locale locale = context.getResources().getConfiguration().getLocales().get(0);
        return context.getString(R.string.pe_battery_info_capacity_mah,
                NumberFormat.getIntegerInstance(locale).format(mah));
    }

    /** A share in percent as the language writes it. */
    @NonNull
    static CharSequence formatPercent(@NonNull Context context, int percent) {
        final Locale locale = context.getResources().getConfiguration().getLocales().get(0);
        return NumberFormat.getPercentInstance(locale).format(percent / 100.0);
    }
}
