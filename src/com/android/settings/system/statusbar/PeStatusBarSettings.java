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
 * Status bar: which notification icons the status bar shows (all, priority only or none) and the
 * system icons the user can turn off (mute, vibrate, battery percentage). Reached from
 * System > System management and from Notifications > General.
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
