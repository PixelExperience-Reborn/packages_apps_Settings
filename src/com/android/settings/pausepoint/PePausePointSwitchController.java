/*
 * SPDX-FileCopyrightText: PixelExperience-Reborn
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.pausepoint;

import android.content.Context;

import com.android.settings.R;
import com.android.settings.core.TogglePreferenceController;

/** The "Use pause point" switch; the system follows it right away. */
public class PePausePointSwitchController extends TogglePreferenceController {

    public PePausePointSwitchController(Context context, String key) {
        super(context, key);
    }

    @Override
    public int getAvailabilityStatus() {
        return AVAILABLE;
    }

    @Override
    public boolean isChecked() {
        return PePausePoint.isEnabled(mContext);
    }

    @Override
    public boolean setChecked(boolean isChecked) {
        PePausePoint.setEnabled(mContext, isChecked);
        return true;
    }

    @Override
    public int getSliceHighlightMenuRes() {
        return R.string.menu_key_apps;
    }
}
