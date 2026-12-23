/*
 * SPDX-FileCopyrightText: PixelExperience-Reborn
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.system.statusbar;

import android.content.Context;
import android.content.pm.PackageManager;
import android.content.res.Resources;
import android.util.Log;

/**
 * Defaults of the status bar that SystemUI keeps in its own resources, read from SystemUI so that
 * the Status bar page shows what the status bar really does while a setting is unset, overlays
 * included.
 */
final class PeSystemUiDefaults {
    private static final String TAG = "PeSystemUiDefaults";
    private static final String SYSTEMUI = "com.android.systemui";

    /** The slots SystemUI hides while Settings.Secure icon_blacklist is unset. */
    private static final String[] HIDDEN_SLOTS_FALLBACK = {"rotate", "headset"};
    /** The most notification icons of the status bar while the user chose no limit. */
    private static final int ICON_LIMIT_FALLBACK = 5;

    private PeSystemUiDefaults() {}

    static String[] hiddenSlots(Context context) {
        final Resources res = systemUiResources(context);
        if (res != null) {
            final int id = res.getIdentifier("config_statusBarIconsToExclude", "array", SYSTEMUI);
            if (id != 0) {
                return res.getStringArray(id);
            }
        }
        return HIDDEN_SLOTS_FALLBACK.clone();
    }

    static int notificationIconLimit(Context context) {
        final Resources res = systemUiResources(context);
        if (res != null) {
            final int id = res.getIdentifier("max_notif_static_icons", "integer", SYSTEMUI);
            if (id != 0) {
                return res.getInteger(id);
            }
        }
        return ICON_LIMIT_FALLBACK;
    }

    private static Resources systemUiResources(Context context) {
        try {
            return context.getPackageManager().getResourcesForApplication(SYSTEMUI);
        } catch (PackageManager.NameNotFoundException e) {
            Log.w(TAG, "SystemUI not found, using built-in defaults");
            return null;
        }
    }
}
