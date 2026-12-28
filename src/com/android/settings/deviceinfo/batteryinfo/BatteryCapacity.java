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
 * <p>Both come from the charger driver through the health HAL: charge_full_design is the design
 * capacity and charge_full what the battery holds when full today, both in uAh (on a POCO F5 Pro
 * charge_full_design reads 5160000, its rated 5160 mAh). The maximum capacity is also shown as
 * a share of the design capacity, not capped at 100%: a new battery can hold a little more.
 *
 * <p>A driver without a design capacity gets the rated capacity of the power profile of the
 * device (battery.capacity) in its place, as battery stats take it.
 */
final class BatteryCapacity {

    /** Unknown capacity or share. */
    static final int UNKNOWN = -1;

    /** A rated capacity below this is the placeholder of the framework power profile. */
    private static final int MIN_RATED_MAH = 100;

    private final long mFullUah;
    private final long mDesignUah;

    @VisibleForTesting
    BatteryCapacity(long fullUah, long designUah, int ratedMah) {
        mFullUah = fullUah;
        mDesignUah = designUah > 0 ? designUah : ratedMah > 0 ? ratedMah * 1000L : UNKNOWN;
    }

    /** Reads the capacities from the battery service and the power profile. */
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
        int ratedMah = UNKNOWN;
        if (designUah <= 0) {
            // The power profile of the framework says 2 mAh for a device that did not set it.
            final double rated = new PowerProfile(context).getBatteryCapacity();
            ratedMah = rated >= MIN_RATED_MAH ? (int) Math.round(rated) : UNKNOWN;
        }
        return new BatteryCapacity(fullUah, designUah, ratedMah);
    }

    /** The design capacity in mAh, or {@link #UNKNOWN}. */
    int getDesignMah() {
        return mDesignUah > 0 ? (int) Math.round(mDesignUah / 1000.0) : UNKNOWN;
    }

    /** What the battery holds when full, in mAh, or {@link #UNKNOWN}. */
    int getMaximumMah() {
        return mFullUah > 0 ? (int) Math.round(mFullUah / 1000.0) : UNKNOWN;
    }

    /** What the battery holds when full, in percent of the design capacity, or UNKNOWN. */
    int getMaximumPercent() {
        if (mFullUah <= 0 || mDesignUah <= 0) {
            return UNKNOWN;
        }
        return (int) Math.round(mFullUah * 100.0 / mDesignUah);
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
