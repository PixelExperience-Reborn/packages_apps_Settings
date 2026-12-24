/*
 * SPDX-FileCopyrightText: PixelExperience-Reborn
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.system.networktraffic;

import android.app.settings.SettingsEnums;

import com.android.settings.R;
import com.android.settings.dashboard.DashboardFragment;
import com.android.settings.search.BaseSearchIndexProvider;
import com.android.settingslib.search.SearchIndexable;

/**
 * System > Status bar > Status bar icons > Network speed: the network speed in the status bar
 * (SystemUI statusbar/policy/NetworkTraffic), hiding it while idle and its unit.
 */
@SearchIndexable
public class PeNetworkTrafficSettings extends DashboardFragment {
    private static final String TAG = "PeNetworkTrafficSettings";

    @Override
    public int getMetricsCategory() {
        return SettingsEnums.SETTINGS_SYSTEM_CATEGORY;
    }

    @Override
    protected int getPreferenceScreenResId() {
        return R.xml.pe_network_traffic_settings;
    }

    @Override
    protected String getLogTag() {
        return TAG;
    }

    public static final BaseSearchIndexProvider SEARCH_INDEX_DATA_PROVIDER =
            new BaseSearchIndexProvider(R.xml.pe_network_traffic_settings);
}
