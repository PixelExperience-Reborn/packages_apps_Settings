/*
 * SPDX-FileCopyrightText: PixelExperience-Reborn
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.pausepoint;

import android.app.settings.SettingsEnums;

import com.android.settings.R;
import com.android.settings.dashboard.DashboardFragment;
import com.android.settings.search.BaseSearchIndexProvider;
import com.android.settingslib.search.SearchIndexable;

/**
 * Pause point: turn it on, pick the apps that pause before they open and the pause points to
 * show, and read the reflections saved on the way. Reached from Apps and from the gear of the
 * pause point screen.
 */
@SearchIndexable
public class PePausePointSettings extends DashboardFragment {
    private static final String TAG = "PePausePointSettings";

    @Override
    public int getMetricsCategory() {
        return SettingsEnums.MANAGE_APPLICATIONS;
    }

    @Override
    protected int getPreferenceScreenResId() {
        return R.xml.pe_pause_point_settings;
    }

    @Override
    protected String getLogTag() {
        return TAG;
    }

    public static final BaseSearchIndexProvider SEARCH_INDEX_DATA_PROVIDER =
            new BaseSearchIndexProvider(R.xml.pe_pause_point_settings);
}
