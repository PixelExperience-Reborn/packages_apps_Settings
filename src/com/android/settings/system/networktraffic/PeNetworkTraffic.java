/*
 * SPDX-FileCopyrightText: PixelExperience-Reborn
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.system.networktraffic;

import android.content.Context;
import android.provider.Settings;

/**
 * The Settings.Secure keys of the status bar network speed indicator, set on the Status bar icons
 * page and the Network speed page; SystemUI (statusbar/policy/NetworkTraffic) reads the same keys
 * with the same defaults.
 */
final class PeNetworkTraffic {
    static final String ENABLED = "pe_network_traffic_enabled";
    static final String AUTOHIDE = "pe_network_traffic_autohide";
    static final String UNIT = "pe_network_traffic_unit";

    /** The main switch of the Network speed page: the same setting as ENABLED. */
    static final String MAIN_SWITCH = "pe_network_traffic_main_switch";

    private PeNetworkTraffic() {}

    /** The Settings.Secure key a preference of the indicator sets. */
    static String setting(String preferenceKey) {
        return MAIN_SWITCH.equals(preferenceKey) ? ENABLED : preferenceKey;
    }

    /** Off by default; hiding while idle is on. */
    static int defaultValue(String key) {
        return ENABLED.equals(key) || UNIT.equals(key) ? 0 : 1;
    }

    static int get(Context context, String key) {
        return Settings.Secure.getInt(context.getContentResolver(), key, defaultValue(key));
    }

    static boolean put(Context context, String key, int value) {
        return Settings.Secure.putInt(context.getContentResolver(), key, value);
    }
}
