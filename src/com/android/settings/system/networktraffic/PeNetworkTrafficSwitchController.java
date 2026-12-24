/*
 * SPDX-FileCopyrightText: PixelExperience-Reborn
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.system.networktraffic;

import android.content.Context;

import com.android.settings.R;
import com.android.settings.core.TogglePreferenceController;

/**
 * A switch of the network speed indicator: its preference key is the Settings.Secure key, except
 * the main switch of the Network speed page (PeNetworkTraffic.setting).
 */
public class PeNetworkTrafficSwitchController extends TogglePreferenceController {

    public PeNetworkTrafficSwitchController(Context context, String key) {
        super(context, key);
    }

    @Override
    public int getAvailabilityStatus() {
        return AVAILABLE;
    }

    @Override
    public boolean isChecked() {
        return PeNetworkTraffic.get(mContext, PeNetworkTraffic.setting(getPreferenceKey())) == 1;
    }

    @Override
    public boolean setChecked(boolean isChecked) {
        return PeNetworkTraffic.put(mContext, PeNetworkTraffic.setting(getPreferenceKey()),
                isChecked ? 1 : 0);
    }

    @Override
    public int getSliceHighlightMenuRes() {
        return R.string.menu_key_system;
    }
}
