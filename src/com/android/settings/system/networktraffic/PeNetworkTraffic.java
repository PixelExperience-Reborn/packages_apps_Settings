/*
 * SPDX-FileCopyrightText: PixelExperience-Reborn
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.system.networktraffic;

import android.content.Context;
import android.provider.Settings;

/**
 * The Settings.Secure keys of the status bar network speed indicator, set on the Status bar page;
 * SystemUI (statusbar/policy/NetworkTraffic) reads the same keys with the same defaults.
 */
final class PeNetworkTraffic {
    static final String ENABLED = "pe_network_traffic_enabled";
    static final String ARROWS = "pe_network_traffic_arrows";
    static final String AUTOHIDE = "pe_network_traffic_autohide";
    static final String UNIT = "pe_network_traffic_unit";

    private PeNetworkTraffic() {}

    /** Off by default; the arrows and hiding while idle are on. */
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
