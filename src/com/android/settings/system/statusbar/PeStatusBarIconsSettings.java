/*
 * SPDX-FileCopyrightText: PixelExperience-Reborn
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.system.statusbar;

import android.app.settings.SettingsEnums;
import android.os.Bundle;

import androidx.preference.Preference;
import androidx.preference.PreferenceGroup;

import com.android.settings.R;
import com.android.settings.dashboard.DashboardFragment;
import com.android.settings.search.BaseSearchIndexProvider;
import com.android.settingslib.search.SearchIndexable;

/**
 * System > Status bar > Status bar icons: what the status bar shows. How many notification icons,
 * in colour or not, and the icon of the app playing music; then the battery (its row opens
 * PeBatteryIconSettings, with the look of the icon and the percentage), the network speed
 * indicator (its row opens PeNetworkTrafficSettings) and every system icon the user can hide, each
 * row led by the icon itself on a tonal tile (PeStatusBarIconTiles).
 */
@SearchIndexable
public class PeStatusBarIconsSettings extends DashboardFragment {
    private static final String TAG = "PeStatusBarIconsSettings";
    private static final String KEY_SYSTEM_ICONS = "pe_status_bar_system_icons";

    @Override
    public int getMetricsCategory() {
        return SettingsEnums.SETTINGS_SYSTEM_CATEGORY;
    }

    @Override
    protected int getPreferenceScreenResId() {
        return R.xml.pe_status_bar_icons_settings;
    }

    @Override
    protected String getLogTag() {
        return TAG;
    }

    @Override
    public void onCreatePreferences(Bundle savedInstanceState, String rootKey) {
        super.onCreatePreferences(savedInstanceState, rootKey);
        final PreferenceGroup systemIcons = findPreference(KEY_SYSTEM_ICONS);
        if (systemIcons != null) {
            PeStatusBarIconTiles.apply(getPrefContext(), systemIcons);
        }
    }

    /**
     * Back from the Battery page or the Network speed page, the icon of its row shows what was
     * chosen there.
     */
    @Override
    public void onResume() {
        super.onResume();
        final Preference battery = findPreference(PeStatusBarIconTiles.KEY_BATTERY);
        if (battery != null) {
            PeStatusBarIconTiles.applyBattery(getPrefContext(), battery);
        }
        final Preference networkSpeed = findPreference(PeStatusBarIconTiles.KEY_NETWORK_SPEED);
        if (networkSpeed != null) {
            PeStatusBarIconTiles.applyNetworkSpeed(getPrefContext(), networkSpeed);
        }
    }

    public static final BaseSearchIndexProvider SEARCH_INDEX_DATA_PROVIDER =
            new BaseSearchIndexProvider(R.xml.pe_status_bar_icons_settings);
}
