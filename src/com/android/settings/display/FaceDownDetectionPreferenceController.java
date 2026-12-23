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
 * Display > Face down detection ({@link Settings.Secure#FACE_DOWN_DETECTION_ENABLED}, on by
 * default): the power manager turns the screen off shortly after the phone is flipped face down.
 * Needs an accelerometer and {@code config_flipToScreenOffEnabled}.
 */
public class FaceDownDetectionPreferenceController extends TogglePreferenceController {

    public FaceDownDetectionPreferenceController(Context context, String key) {
        super(context, key);
    }

    @Override
    public int getAvailabilityStatus() {
        if (!mContext.getResources().getBoolean(
                com.android.internal.R.bool.config_flipToScreenOffEnabled)) {
            return UNSUPPORTED_ON_DEVICE;
        }
        final SensorManager sensorManager = mContext.getSystemService(SensorManager.class);
        return sensorManager != null
                && sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) != null
                ? AVAILABLE : UNSUPPORTED_ON_DEVICE;
    }

    @Override
    public boolean isChecked() {
        return Settings.Secure.getInt(mContext.getContentResolver(),
                Settings.Secure.FACE_DOWN_DETECTION_ENABLED, 1) != 0;
    }

    @Override
    public boolean setChecked(boolean isChecked) {
        return Settings.Secure.putInt(mContext.getContentResolver(),
                Settings.Secure.FACE_DOWN_DETECTION_ENABLED, isChecked ? 1 : 0);
    }

    @Override
    public int getSliceHighlightMenuRes() {
        return R.string.menu_key_display;
    }
}
