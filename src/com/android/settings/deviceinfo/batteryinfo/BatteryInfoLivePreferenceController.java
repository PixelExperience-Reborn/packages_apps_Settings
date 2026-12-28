/*
 * SPDX-FileCopyrightText: PixelExperience-Reborn
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.deviceinfo.batteryinfo;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.DefaultLifecycleObserver;
import androidx.lifecycle.LifecycleOwner;
import androidx.preference.Preference;
import androidx.preference.PreferenceScreen;

import com.android.settings.R;
import com.android.settings.core.BasePreferenceController;
import com.android.settingslib.fuelgauge.BatteryUtils;

/**
 * A row of Battery information whose value comes from the battery broadcast of the battery
 * service. While the page is shown the row follows the broadcast, so the temperature and the
 * voltage are current. A value the broadcast does not hold reads "Unavailable", as the cycle
 * count of AOSP does.
 */
public abstract class BatteryInfoLivePreferenceController extends BasePreferenceController
        implements DefaultLifecycleObserver {

    private final BroadcastReceiver mReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            mBatteryIntent = intent;
            if (mPreference != null) {
                refreshSummary(mPreference);
            }
        }
    };

    @Nullable
    private Preference mPreference;
    @Nullable
    private Intent mBatteryIntent;
    private boolean mRegistered;

    protected BatteryInfoLivePreferenceController(Context context, String preferenceKey) {
        super(context, preferenceKey);
    }

    @Override
    public int getAvailabilityStatus() {
        return AVAILABLE;
    }

    @Override
    public void displayPreference(PreferenceScreen screen) {
        super.displayPreference(screen);
        mPreference = screen.findPreference(getPreferenceKey());
    }

    @Override
    public void onStart(@NonNull LifecycleOwner owner) {
        if (!mRegistered) {
            mBatteryIntent = mContext.registerReceiver(mReceiver,
                    new IntentFilter(Intent.ACTION_BATTERY_CHANGED), Context.RECEIVER_EXPORTED);
            mRegistered = true;
        }
    }

    @Override
    public void onStop(@NonNull LifecycleOwner owner) {
        if (mRegistered) {
            mContext.unregisterReceiver(mReceiver);
            mRegistered = false;
        }
    }

    @Override
    public CharSequence getSummary() {
        final Intent intent = mBatteryIntent != null
                ? mBatteryIntent
                : BatteryUtils.getBatteryIntent(mContext);
        final CharSequence value = intent != null ? getValue(intent) : null;
        return value != null
                ? value
                : mContext.getText(R.string.battery_cycle_count_not_available);
    }

    /** The value of this row in the battery broadcast, or null when it holds none. */
    @Nullable
    protected abstract CharSequence getValue(@NonNull Intent batteryIntent);
}
