/*
 * SPDX-FileCopyrightText: PixelExperience-Reborn
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.system.statusbar;

import android.content.Context;
import android.os.UserHandle;
import android.os.Vibrator;
import android.provider.Settings;

import com.android.settings.R;
import com.android.settings.core.TogglePreferenceController;

/**
 * A system icon of the status bar the user can turn off. The key of the preference is the
 * Settings.Secure key that SystemUI reads: the mute icon (on by default) and the vibrate icon
 * (off by default, and only on a device that vibrates).
 */
public class PeStatusBarIconSwitchController extends TogglePreferenceController {

    public PeStatusBarIconSwitchController(Context context, String key) {
        super(context, key);
    }

    @Override
    public int getAvailabilityStatus() {
        if (Settings.Secure.STATUS_BAR_SHOW_VIBRATE_ICON.equals(getPreferenceKey())) {
            final Vibrator vibrator = mContext.getSystemService(Vibrator.class);
            return vibrator != null && vibrator.hasVibrator() ? AVAILABLE : UNSUPPORTED_ON_DEVICE;
        }
        return AVAILABLE;
    }

    @Override
    public boolean isChecked() {
        return Settings.Secure.getIntForUser(mContext.getContentResolver(), getPreferenceKey(),
                defaultValue(), UserHandle.USER_CURRENT) != 0;
    }

    @Override
    public boolean setChecked(boolean isChecked) {
        return Settings.Secure.putIntForUser(mContext.getContentResolver(), getPreferenceKey(),
                isChecked ? 1 : 0, UserHandle.USER_CURRENT);
    }

    private int defaultValue() {
        return Settings.Secure.STATUS_BAR_SHOW_MUTE_ICON.equals(getPreferenceKey()) ? 1 : 0;
    }

    @Override
    public int getSliceHighlightMenuRes() {
        return R.string.menu_key_system;
    }
}
