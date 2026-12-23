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

import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import android.os.Vibrator;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

@RunWith(RobolectricTestRunner.class)
public class VibrationIntensityMigrationTest {

    private static VibrationPreferenceConfig config(int defaultIntensity, int stored) {
        final VibrationPreferenceConfig config = mock(VibrationPreferenceConfig.class);
        when(config.getDefaultIntensity()).thenReturn(defaultIntensity);
        when(config.readIntensity()).thenReturn(stored);
        when(config.getSettingKey()).thenReturn("key");
        return config;
    }

    @Test
    public void mediumWithHighDefault_movesToHigh() {
        final VibrationPreferenceConfig config =
                config(Vibrator.VIBRATION_INTENSITY_HIGH, Vibrator.VIBRATION_INTENSITY_MEDIUM);
        VibrationIntensityMigration.migrate(config);
        verify(config).updateIntensity(Vibrator.VIBRATION_INTENSITY_HIGH);
    }

    @Test
    public void offOrLowWithHighDefault_isKept() {
        for (int stored : new int[] {Vibrator.VIBRATION_INTENSITY_OFF,
                Vibrator.VIBRATION_INTENSITY_LOW, Vibrator.VIBRATION_INTENSITY_HIGH}) {
            final VibrationPreferenceConfig config =
                    config(Vibrator.VIBRATION_INTENSITY_HIGH, stored);
            VibrationIntensityMigration.migrate(config);
            verify(config, never()).updateIntensity(anyInt());
        }
    }

    @Test
    public void mediumWithMediumDefault_isKept() {
        final VibrationPreferenceConfig config =
                config(Vibrator.VIBRATION_INTENSITY_MEDIUM, Vibrator.VIBRATION_INTENSITY_MEDIUM);
        VibrationIntensityMigration.migrate(config);
        verify(config, never()).updateIntensity(anyInt());
    }
}
