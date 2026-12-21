/*
 * SPDX-FileCopyrightText: PixelExperience-Reborn
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.system.statusbar;

import android.content.Context;

import com.android.settings.R;
import com.android.settings.core.BasePreferenceController;
import com.android.settings.notification.NotificationBackend;

/**
 * The Status bar entry of System and of Notifications. Its summary names which notification icons
 * the status bar shows.
 */
public class PeStatusBarPreferenceController extends BasePreferenceController {

    private final NotificationBackend mBackend = new NotificationBackend();

    public PeStatusBarPreferenceController(Context context, String key) {
        super(context, key);
    }

    @Override
    public int getAvailabilityStatus() {
        return AVAILABLE;
    }

    @Override
    public CharSequence getSummary() {
        return mContext.getString(R.string.pe_status_bar_summary, mContext.getString(
                PeStatusBarNotificationIcons.label(
                        PeStatusBarNotificationIcons.get(mContext, mBackend))));
    }
}
