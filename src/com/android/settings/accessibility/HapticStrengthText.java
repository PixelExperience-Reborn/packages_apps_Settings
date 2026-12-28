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
import android.icu.text.NumberFormat;
import android.os.vibrator.HapticStrength;

import com.android.settings.R;

/** Texts of the strength of a kind of vibration, as the vibration sliders set it. */
public final class HapticStrengthText {
    private HapticStrengthText() {}

    /** The strength in percent, as the user's language writes it: "70 %", or "off" for 0. */
    public static CharSequence format(Context context, int percent) {
        if (percent <= 0) {
            return context.getText(R.string.pe_haptic_level_off);
        }
        return NumberFormat.getPercentInstance(
                context.getResources().getConfiguration().getLocales().get(0))
                .format(percent / 100.0);
    }

    /** The strength at a position of a vibration slider that sets the strength. */
    public static CharSequence formatPosition(Context context, int position) {
        return format(context, HapticStrength.percentAt(position));
    }
}
