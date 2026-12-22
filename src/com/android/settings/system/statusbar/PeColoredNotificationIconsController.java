/*
 * SPDX-FileCopyrightText: PixelExperience-Reborn
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.system.statusbar;

import android.content.Context;
import android.database.ContentObserver;
import android.net.Uri;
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
 * Colour notification icons: every notification icon of the status bar is a colour rounded square
 * tile, the icon of the app that posted it or its small icon on a tile of its colour, instead of
 * the monochrome small icon (Settings.Secure.STATUS_BAR_COLORED_NOTIFICATION_ICONS, off by
 * default). Shown in Notifications
 * and on the Status bar page; greyed out while the status bar shows no notification icons.
 */
public class PeColoredNotificationIconsController extends TogglePreferenceController
        implements LifecycleObserver, OnStart, OnStop {

    private static final Uri NOTIFICATION_ICONS_URI =
            Settings.Secure.getUriFor(Settings.Secure.STATUS_BAR_SHOW_NOTIFICATION_ICONS);
    private static final Uri COLORED_ICONS_URI =
            Settings.Secure.getUriFor(Settings.Secure.STATUS_BAR_COLORED_NOTIFICATION_ICONS);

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

    public PeColoredNotificationIconsController(Context context, String key) {
        super(context, key);
    }

    @Override
    public void displayPreference(PreferenceScreen screen) {
        super.displayPreference(screen);
        mPreference = screen.findPreference(getPreferenceKey());
    }

    /**
     * Follows both settings while the page shows, so that choosing no notification icons on the
     * Status bar page greys this switch out at once.
     */
    @Override
    public void onStart() {
        mContext.getContentResolver().registerContentObserver(NOTIFICATION_ICONS_URI,
                false /* notifyForDescendants */, mObserver);
        mContext.getContentResolver().registerContentObserver(COLORED_ICONS_URI,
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
                Settings.Secure.STATUS_BAR_COLORED_NOTIFICATION_ICONS, 0,
                UserHandle.USER_CURRENT) != 0;
    }

    @Override
    public boolean setChecked(boolean isChecked) {
        return Settings.Secure.putIntForUser(mContext.getContentResolver(),
                Settings.Secure.STATUS_BAR_COLORED_NOTIFICATION_ICONS, isChecked ? 1 : 0,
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
                ? R.string.pe_colored_notification_icons_summary
                : R.string.pe_colored_notification_icons_hidden_summary);
    }

    /** Whether the status bar shows notification icons at all (the Status bar page sets this). */
    private boolean areNotificationIconsShown() {
        return Settings.Secure.getIntForUser(mContext.getContentResolver(),
                Settings.Secure.STATUS_BAR_SHOW_NOTIFICATION_ICONS, 1,
                UserHandle.USER_CURRENT) != 0;
    }

    @Override
    public int getSliceHighlightMenuRes() {
        return R.string.menu_key_notifications;
    }
}
