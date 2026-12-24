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
 * System > Status bar: which notifications put an icon in the status bar (all, priority only or
 * none) and the entry of Status bar icons (PeStatusBarIconsSettings), the page that chooses what
 * the status bar shows. Reached from System > System management only.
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
