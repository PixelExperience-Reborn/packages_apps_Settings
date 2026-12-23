/*
 * Copyright (C) 2026 PixelExperience-Reborn
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.android.settings.accessibility;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Vibrator;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.annotation.VisibleForTesting;

import com.android.settings.R;
import com.android.settings.accessibility.AlarmVibrationIntensityPreferenceController.AlarmVibrationPreferenceConfig;
import com.android.settings.accessibility.NotificationVibrationIntensityPreferenceController.NotificationVibrationPreferenceConfig;

/**
 * Keeps the vibration the user had when a device moves from on/off vibration settings to
 * intensity levels.
 *
 * <p>With one supported level, Settings shows switches, and a switch turned on stores the
 * default intensity of its kind. The vibrator service scales each vibration by how far its
 * intensity is from the default. A device that offers levels and makes HIGH the default of a
 * kind would then play a stored MEDIUM, which only meant "on", weaker than before. That value is
 * moved to the new default once, so the same vibration plays; values the user chose on the new
 * levels are never touched again.
 */
public final class VibrationIntensityMigration {
    private static final String TAG = "VibrationIntensityMigration";
    @VisibleForTesting
    static final String PREFERENCES = "pe_vibration_intensity";
    @VisibleForTesting
    static final String KEY_DONE = "levels_migrated";

    private VibrationIntensityMigration() {}

    /** Moves the intensities, once for each user. */
    public static void migrate(@NonNull Context context) {
        final Context storage = context.createDeviceProtectedStorageContext();
        final SharedPreferences preferences =
                storage.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE);
        if (preferences.getBoolean(KEY_DONE, false)) {
            return;
        }
        final Vibrator vibrator = context.getSystemService(Vibrator.class);
        if (vibrator == null || !vibrator.hasVibrator()) {
            preferences.edit().putBoolean(KEY_DONE, true).apply();
            return;
        }
        if (context.getResources().getInteger(
                R.integer.config_vibration_supported_intensity_levels) > 1) {
            migrate(new RingVibrationPreferenceConfig(context));
            migrate(new NotificationVibrationPreferenceConfig(context));
            migrate(new AlarmVibrationPreferenceConfig(context));
        }
        preferences.edit().putBoolean(KEY_DONE, true).apply();
    }

    @VisibleForTesting
    static void migrate(@NonNull VibrationPreferenceConfig config) {
        if (config.getDefaultIntensity() == Vibrator.VIBRATION_INTENSITY_HIGH
                && config.readIntensity() == Vibrator.VIBRATION_INTENSITY_MEDIUM) {
            config.updateIntensity(Vibrator.VIBRATION_INTENSITY_HIGH);
            Log.i(TAG, "Moved " + config.getSettingKey() + " to the new default intensity");
        }
    }
}
