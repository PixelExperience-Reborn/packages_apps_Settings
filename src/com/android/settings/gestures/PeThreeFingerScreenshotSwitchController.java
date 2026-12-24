/*
 * SPDX-FileCopyrightText: PixelExperience-Reborn
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.gestures;

import android.content.Context;

import com.android.settings.R;
import com.android.settings.core.TogglePreferenceController;

/**
 * The main switch of System > Gestures > Three-finger screenshot
 * ({@link android.provider.Settings.Secure#THREE_FINGER_SCREENSHOT_ENABLED}).
 */
public class PeThreeFingerScreenshotSwitchController extends TogglePreferenceController {

    public PeThreeFingerScreenshotSwitchController(Context context, String key) {
        super(context, key);
    }

    @Override
    public int getAvailabilityStatus() {
        return PeThreeFingerScreenshotPreferenceController.isAvailable(mContext)
                ? AVAILABLE : UNSUPPORTED_ON_DEVICE;
    }

    @Override
    public boolean isChecked() {
        return PeThreeFingerScreenshotPreferenceController.isEnabled(mContext);
    }

    @Override
    public boolean setChecked(boolean isChecked) {
        return PeThreeFingerScreenshotPreferenceController.setEnabled(mContext, isChecked);
    }

    @Override
    public int getSliceHighlightMenuRes() {
        return R.string.menu_key_system;
    }
}
