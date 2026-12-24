/*
 * SPDX-FileCopyrightText: PixelExperience-Reborn
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.display.darkmode;

import android.content.Context;
import android.provider.Settings;

import com.android.settings.R;
import com.android.settings.core.TogglePreferenceController;

/**
 * Display > Dark theme > Pure black, on the screen built from XML: reads and writes
 * {@link Settings.Secure#PURE_BLACK_THEME_ENABLED}. SystemUI rebuilds the theme colors when it
 * changes. {@link PureBlackThemeSwitchPreference} is the same switch on the Catalyst screen.
 */
public class PureBlackThemePreferenceController extends TogglePreferenceController {

    public PureBlackThemePreferenceController(Context context, String key) {
        super(context, key);
    }

    @Override
    public int getAvailabilityStatus() {
        return AVAILABLE;
    }

    @Override
    public boolean isChecked() {
        return Settings.Secure.getInt(mContext.getContentResolver(),
                Settings.Secure.PURE_BLACK_THEME_ENABLED, 0) != 0;
    }

    @Override
    public boolean setChecked(boolean isChecked) {
        return Settings.Secure.putInt(mContext.getContentResolver(),
                Settings.Secure.PURE_BLACK_THEME_ENABLED, isChecked ? 1 : 0);
    }

    @Override
    public int getSliceHighlightMenuRes() {
        return R.string.menu_key_display;
    }
}
