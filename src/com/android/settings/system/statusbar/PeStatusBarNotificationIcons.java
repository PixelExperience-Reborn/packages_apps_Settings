/*
 * SPDX-FileCopyrightText: PixelExperience-Reborn
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.system.statusbar;

import android.content.Context;
import android.provider.Settings;

import com.android.settings.R;
import com.android.settings.notification.NotificationBackend;

/**
 * Which notifications show an icon in the status bar. "None" is
 * Settings.Secure.STATUS_BAR_SHOW_NOTIFICATION_ICONS off; otherwise "Priority only" hides the
 * icons of silent notifications (the setting of NotificationManager that the status bar of
 * SystemUI follows) and "All" shows them.
 */
final class PeStatusBarNotificationIcons {
    static final int ALL = 0;
    static final int PRIORITY = 1;
    static final int NONE = 2;

    private PeStatusBarNotificationIcons() {}

    static int get(Context context, NotificationBackend backend) {
        if (Settings.Secure.getInt(context.getContentResolver(),
                Settings.Secure.STATUS_BAR_SHOW_NOTIFICATION_ICONS, 1) == 0) {
            return NONE;
        }
        return backend.shouldHideSilentStatusBarIcons(context) ? PRIORITY : ALL;
    }

    static void set(Context context, NotificationBackend backend, int mode) {
        if (mode != NONE) {
            backend.setHideSilentStatusIcons(mode == PRIORITY);
        }
        Settings.Secure.putInt(context.getContentResolver(),
                Settings.Secure.STATUS_BAR_SHOW_NOTIFICATION_ICONS, mode == NONE ? 0 : 1);
    }

    static int label(int mode) {
        switch (mode) {
            case NONE:
                return R.string.pe_status_bar_notification_icons_none;
            case PRIORITY:
                return R.string.pe_status_bar_notification_icons_priority;
            default:
                return R.string.pe_status_bar_notification_icons_all;
        }
    }
}
