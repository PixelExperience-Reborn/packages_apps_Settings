/*
 * SPDX-FileCopyrightText: PixelExperience-Reborn
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.deviceinfo.firmwareversion;

import android.content.Context;

import androidx.preference.PreferenceScreen;

import com.android.settings.R;
import com.android.settings.core.BasePreferenceController;
import com.android.settingslib.widget.LayoutPreference;

/** PixelExperience and device cards of the Android version screen (XML screen). */
public class PeFirmwareHeaderPreferenceController extends BasePreferenceController {

    public PeFirmwareHeaderPreferenceController(Context context, String key) {
        super(context, key);
    }

    @Override
    public int getAvailabilityStatus() {
        return AVAILABLE_UNSEARCHABLE;
    }

    @Override
    public void displayPreference(PreferenceScreen screen) {
        super.displayPreference(screen);
        LayoutPreference preference = screen.findPreference(getPreferenceKey());
        if (preference != null) {
            PeFirmwareHeader.bind(mContext, preference.findViewById(R.id.pe_firmware_header));
        }
    }
}
