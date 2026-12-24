/*
 * SPDX-FileCopyrightText: PixelExperience-Reborn
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.gestures;

import android.content.Context;
import android.content.pm.PackageManager;
import android.os.UserHandle;
import android.provider.Settings;

import com.android.settings.R;
import com.android.settings.core.BasePreferenceController;

/**
 * System > Gestures > Three-finger screenshot: the entry that opens the page, with On or Off
 * below it. Also reads and writes {@link Settings.Secure#THREE_FINGER_SCREENSHOT_ENABLED} for the
 * switch on the page; the default comes from the framework, like the window manager reads it.
 */
public class PeThreeFingerScreenshotPreferenceController extends BasePreferenceController {

    public PeThreeFingerScreenshotPreferenceController(Context context, String key) {
        super(context, key);
    }

    @Override
    public int getAvailabilityStatus() {
        return isAvailable(mContext) ? AVAILABLE : UNSUPPORTED_ON_DEVICE;
    }

    @Override
    public CharSequence getSummary() {
        return mContext.getText(isEnabled(mContext)
                ? R.string.gesture_setting_on : R.string.gesture_setting_off);
    }

    @Override
    public int getSliceHighlightMenuRes() {
        return R.string.menu_key_system;
    }

    /** The gesture needs a touchscreen. */
    static boolean isAvailable(Context context) {
        return context.getPackageManager().hasSystemFeature(PackageManager.FEATURE_TOUCHSCREEN);
    }

    static boolean isEnabled(Context context) {
        final int byDefault = context.getResources().getBoolean(
                com.android.internal.R.bool.config_threeFingerScreenshotEnabledByDefault) ? 1 : 0;
        return Settings.Secure.getIntForUser(context.getContentResolver(),
                Settings.Secure.THREE_FINGER_SCREENSHOT_ENABLED, byDefault,
                UserHandle.USER_CURRENT) != 0;
    }

    static boolean setEnabled(Context context, boolean enabled) {
        return Settings.Secure.putIntForUser(context.getContentResolver(),
                Settings.Secure.THREE_FINGER_SCREENSHOT_ENABLED, enabled ? 1 : 0,
                UserHandle.USER_CURRENT);
    }
}
