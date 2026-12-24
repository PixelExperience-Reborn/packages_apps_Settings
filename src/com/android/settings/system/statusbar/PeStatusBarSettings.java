/*
 * SPDX-FileCopyrightText: PixelExperience-Reborn
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.system.statusbar;

import android.app.settings.SettingsEnums;

import com.android.settings.R;
import com.android.settings.dashboard.DashboardFragment;
import com.android.settings.search.BaseSearchIndexProvider;
import com.android.settingslib.search.SearchIndexable;

/**
 * Status bar, the one place for the icons of the status bar: which notification icons it shows
 * (all, priority only or none), how many (1, 3, 5 or 7), the icon of the app playing music and
 * whether in colour; the network speed
 * indicator with its arrows, hiding while idle and unit; and the system icons the user can hide
 * (Bluetooth, location, VPN, hotspot, mute, vibrate, Do Not Disturb, alarm, NFC, headphones, cast,
 * Data Saver, work profile, Wi-Fi, mobile, airplane) and the battery percentage. Reached from
 * System > System management only.
 */
@SearchIndexable
public class PeStatusBarSettings extends DashboardFragment {
    private static final String TAG = "PeStatusBarSettings";

    @Override
    public int getMetricsCategory() {
        return SettingsEnums.SETTINGS_SYSTEM_CATEGORY;
    }

    @Override
    protected int getPreferenceScreenResId() {
        return R.xml.pe_status_bar_settings;
    }

    @Override
    protected String getLogTag() {
        return TAG;
    }

    public static final BaseSearchIndexProvider SEARCH_INDEX_DATA_PROVIDER =
            new BaseSearchIndexProvider(R.xml.pe_status_bar_settings);
}
