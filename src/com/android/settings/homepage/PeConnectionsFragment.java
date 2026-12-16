/*
 * SPDX-FileCopyrightText: PixelExperience-Reborn
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.homepage;

import android.app.settings.SettingsEnums;

import com.android.settings.R;
import com.android.settings.dashboard.DashboardFragment;

/**
 * Connections, opened from the title of the connections card of the homepage header:
 * Network &amp; internet and Connected devices, the homepage entries the card replaces, so
 * that both stay one tap away. Not indexed for search: the two pages it leads to are.
 */
public class PeConnectionsFragment extends DashboardFragment {
    private static final String TAG = "PeConnectionsFragment";

    @Override
    public int getMetricsCategory() {
        return SettingsEnums.SETTINGS_NETWORK_CATEGORY;
    }

    @Override
    protected int getPreferenceScreenResId() {
        return R.xml.pe_connections;
    }

    @Override
    protected String getLogTag() {
        return TAG;
    }
}
