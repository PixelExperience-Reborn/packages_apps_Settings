/*
 * SPDX-FileCopyrightText: PixelExperience-Reborn
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.display;

import android.content.Context;
import android.provider.Settings;

import com.android.settings.R;
import com.android.settings.core.TogglePreferenceController;

/**
 * Display > Tap to sleep: a double tap on an empty area of the home screen turns off the
 * screen, next to Tap to wake. The launcher (Launcher3, QuickstepLauncher) reads
 * Settings.Secure {@link #SETTING} with the same default: on until the user turns it off.
 */
public class PeDoubleTapToSleepPreferenceController extends TogglePreferenceController {

    /** The Settings.Secure key, also the key of the preference. */
    public static final String SETTING = "pe_double_tap_to_sleep";

    public PeDoubleTapToSleepPreferenceController(Context context, String key) {
        super(context, key);
    }

    @Override
    public int getAvailabilityStatus() {
        return AVAILABLE;
    }

    @Override
    public boolean isChecked() {
        return Settings.Secure.getInt(mContext.getContentResolver(), SETTING, 1) != 0;
    }

    @Override
    public boolean setChecked(boolean isChecked) {
        return Settings.Secure.putInt(mContext.getContentResolver(), SETTING, isChecked ? 1 : 0);
    }

    @Override
    public int getSliceHighlightMenuRes() {
        return R.string.menu_key_display;
    }
}
