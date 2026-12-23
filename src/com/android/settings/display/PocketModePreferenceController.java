/*
 * SPDX-FileCopyrightText: PixelExperience-Reborn
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.display;

import android.content.Context;
import android.hardware.Sensor;
import android.hardware.SensorManager;
import android.provider.Settings;

import com.android.settings.R;
import com.android.settings.core.TogglePreferenceController;

/**
 * Display > Pocket mode ({@link Settings.Secure#POCKET_MODE_ENABLED}): while the lock screen
 * shows and the phone is in a pocket, the window manager blocks touches and buttons. Needs a
 * proximity sensor.
 */
public class PocketModePreferenceController extends TogglePreferenceController {

    public PocketModePreferenceController(Context context, String key) {
        super(context, key);
    }

    @Override
    public int getAvailabilityStatus() {
        final SensorManager sensorManager = mContext.getSystemService(SensorManager.class);
        return sensorManager != null
                && sensorManager.getDefaultSensor(Sensor.TYPE_PROXIMITY) != null
                ? AVAILABLE : UNSUPPORTED_ON_DEVICE;
    }

    @Override
    public boolean isChecked() {
        final int defaultValue = mContext.getResources().getBoolean(
                com.android.internal.R.bool.config_pocketModeEnabledByDefault) ? 1 : 0;
        return Settings.Secure.getInt(mContext.getContentResolver(),
                Settings.Secure.POCKET_MODE_ENABLED, defaultValue) != 0;
    }

    @Override
    public boolean setChecked(boolean isChecked) {
        return Settings.Secure.putInt(mContext.getContentResolver(),
                Settings.Secure.POCKET_MODE_ENABLED, isChecked ? 1 : 0);
    }

    @Override
    public int getSliceHighlightMenuRes() {
        return R.string.menu_key_display;
    }
}
