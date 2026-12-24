/*
 * SPDX-FileCopyrightText: PixelExperience-Reborn
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.system.statusbar;

import android.content.Context;
import android.database.ContentObserver;
import android.os.Handler;
import android.os.Looper;
import android.os.UserHandle;
import android.provider.Settings;

import androidx.preference.Preference;
import androidx.preference.PreferenceScreen;

import com.android.settings.R;
import com.android.settings.core.TogglePreferenceController;
import com.android.settingslib.core.lifecycle.LifecycleObserver;
import com.android.settingslib.core.lifecycle.events.OnStart;
import com.android.settingslib.core.lifecycle.events.OnStop;

/**
 * The icon of the app playing music or video, shown among the notification icons of the status
 * bar while it plays (Settings.Secure.STATUS_BAR_SHOW_MEDIA_ICON, on by default). Greyed out while
 * the status bar shows no notification icons.
 */
public class PeMediaIconController extends TogglePreferenceController
        implements LifecycleObserver, OnStart, OnStop {

    private final ContentObserver mObserver =
            new ContentObserver(new Handler(Looper.getMainLooper())) {
        @Override
        public void onChange(boolean selfChange) {
            if (mPreference != null) {
                updateState(mPreference);
            }
        }
    };

    private Preference mPreference;

    public PeMediaIconController(Context context, String key) {
        super(context, key);
    }

    @Override
    public void displayPreference(PreferenceScreen screen) {
        super.displayPreference(screen);
        mPreference = screen.findPreference(getPreferenceKey());
    }

    /** Choosing no notification icons on the same page greys this switch out at once. */
    @Override
    public void onStart() {
        mContext.getContentResolver().registerContentObserver(
                Settings.Secure.getUriFor(Settings.Secure.STATUS_BAR_SHOW_NOTIFICATION_ICONS),
                false /* notifyForDescendants */, mObserver);
    }

    @Override
    public void onStop() {
        mContext.getContentResolver().unregisterContentObserver(mObserver);
    }

    @Override
    public int getAvailabilityStatus() {
        return AVAILABLE;
    }

    @Override
    public boolean isChecked() {
        return Settings.Secure.getIntForUser(mContext.getContentResolver(),
                Settings.Secure.STATUS_BAR_SHOW_MEDIA_ICON, 1, UserHandle.USER_CURRENT) != 0;
    }

    @Override
    public boolean setChecked(boolean isChecked) {
        return Settings.Secure.putIntForUser(mContext.getContentResolver(),
                Settings.Secure.STATUS_BAR_SHOW_MEDIA_ICON, isChecked ? 1 : 0,
                UserHandle.USER_CURRENT);
    }

    @Override
    public void updateState(Preference preference) {
        super.updateState(preference);
        preference.setEnabled(areNotificationIconsShown());
        refreshSummary(preference);
    }

    @Override
    public CharSequence getSummary() {
        return mContext.getText(areNotificationIconsShown()
                ? R.string.pe_status_bar_media_icon_summary
                : R.string.pe_colored_notification_icons_hidden_summary);
    }

    private boolean areNotificationIconsShown() {
        return Settings.Secure.getIntForUser(mContext.getContentResolver(),
                Settings.Secure.STATUS_BAR_SHOW_NOTIFICATION_ICONS, 1,
                UserHandle.USER_CURRENT) != 0;
    }

    @Override
    public int getSliceHighlightMenuRes() {
        return R.string.menu_key_system;
    }
}
