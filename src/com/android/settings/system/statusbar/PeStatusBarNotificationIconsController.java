/*
 * SPDX-FileCopyrightText: PixelExperience-Reborn
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.system.statusbar;

import android.content.Context;
import android.os.UserManager;

import androidx.annotation.VisibleForTesting;
import androidx.preference.Preference;
import androidx.preference.PreferenceScreen;

import com.android.settings.core.BasePreferenceController;
import com.android.settings.notification.NotificationBackend;
import com.android.settingslib.widget.SelectorWithWidgetPreference;

/**
 * The "Notification icons" category of the Status bar page: one radio button for each of All,
 * Priority only and None.
 */
public class PeStatusBarNotificationIconsController extends BasePreferenceController
        implements SelectorWithWidgetPreference.OnClickListener {

    @VisibleForTesting
    static final String KEY_ALL = "pe_status_bar_notification_icons_all";
    @VisibleForTesting
    static final String KEY_PRIORITY = "pe_status_bar_notification_icons_priority";
    @VisibleForTesting
    static final String KEY_NONE = "pe_status_bar_notification_icons_none";

    private NotificationBackend mBackend = new NotificationBackend();
    private SelectorWithWidgetPreference mAll;
    private SelectorWithWidgetPreference mPriority;
    private SelectorWithWidgetPreference mNone;

    public PeStatusBarNotificationIconsController(Context context, String key) {
        super(context, key);
    }

    @VisibleForTesting
    void setBackend(NotificationBackend backend) {
        mBackend = backend;
    }

    @Override
    public int getAvailabilityStatus() {
        // The icons of silent notifications are a setting of the device owner's profile.
        return UserManager.get(mContext).isGuestUser() ? DISABLED_FOR_USER : AVAILABLE;
    }

    @Override
    public void displayPreference(PreferenceScreen screen) {
        super.displayPreference(screen);
        mAll = bind(screen, KEY_ALL);
        mPriority = bind(screen, KEY_PRIORITY);
        mNone = bind(screen, KEY_NONE);
    }

    private SelectorWithWidgetPreference bind(PreferenceScreen screen, String key) {
        final SelectorWithWidgetPreference preference = screen.findPreference(key);
        if (preference != null) {
            preference.setOnClickListener(this);
        }
        return preference;
    }

    @Override
    public void updateState(Preference preference) {
        super.updateState(preference);
        final int mode = PeStatusBarNotificationIcons.get(mContext, mBackend);
        setChecked(mAll, mode == PeStatusBarNotificationIcons.ALL);
        setChecked(mPriority, mode == PeStatusBarNotificationIcons.PRIORITY);
        setChecked(mNone, mode == PeStatusBarNotificationIcons.NONE);
    }

    private static void setChecked(SelectorWithWidgetPreference preference, boolean checked) {
        if (preference != null) {
            preference.setChecked(checked);
        }
    }

    @Override
    public void onRadioButtonClicked(SelectorWithWidgetPreference emitter) {
        final int mode;
        if (emitter == mNone) {
            mode = PeStatusBarNotificationIcons.NONE;
        } else if (emitter == mPriority) {
            mode = PeStatusBarNotificationIcons.PRIORITY;
        } else {
            mode = PeStatusBarNotificationIcons.ALL;
        }
        PeStatusBarNotificationIcons.set(mContext, mBackend, mode);
        setChecked(mAll, mode == PeStatusBarNotificationIcons.ALL);
        setChecked(mPriority, mode == PeStatusBarNotificationIcons.PRIORITY);
        setChecked(mNone, mode == PeStatusBarNotificationIcons.NONE);
    }
}
