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

import androidx.preference.ListPreference;
import androidx.preference.Preference;
import androidx.preference.PreferenceScreen;

import com.android.settings.R;
import com.android.settings.core.BasePreferenceController;
import com.android.settingslib.core.lifecycle.LifecycleObserver;
import com.android.settingslib.core.lifecycle.events.OnStart;
import com.android.settingslib.core.lifecycle.events.OnStop;

/**
 * How many notification icons the status bar shows before the overflow dot: 1, 3, 5 or 7
 * (Settings.Secure.STATUS_BAR_NOTIFICATION_ICON_LIMIT). While the setting is unset the list shows
 * the default of the status bar. Greyed out while the status bar shows no notification icons.
 */
public class PeNotificationIconLimitController extends BasePreferenceController
        implements Preference.OnPreferenceChangeListener, LifecycleObserver, OnStart, OnStop {

    private final ContentObserver mObserver =
            new ContentObserver(new Handler(Looper.getMainLooper())) {
        @Override
        public void onChange(boolean selfChange) {
            if (mPreference != null) {
                updateState(mPreference);
            }
        }
    };

    private ListPreference mPreference;

    public PeNotificationIconLimitController(Context context, String key) {
        super(context, key);
    }

    @Override
    public int getAvailabilityStatus() {
        return AVAILABLE;
    }

    @Override
    public void displayPreference(PreferenceScreen screen) {
        super.displayPreference(screen);
        mPreference = screen.findPreference(getPreferenceKey());
    }

    /** Choosing no notification icons on the same page greys the list out at once. */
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
    public void updateState(Preference preference) {
        super.updateState(preference);
        final ListPreference list = (ListPreference) preference;
        final String value = String.valueOf(limit());
        list.setValue(value);
        // A default of SystemUI that the list does not offer still reads as its number.
        list.setSummary(list.getEntry() != null ? list.getEntry() : value);
        list.setEnabled(Settings.Secure.getIntForUser(mContext.getContentResolver(),
                Settings.Secure.STATUS_BAR_SHOW_NOTIFICATION_ICONS, 1,
                UserHandle.USER_CURRENT) != 0);
    }

    @Override
    public boolean onPreferenceChange(Preference preference, Object newValue) {
        final ListPreference list = (ListPreference) preference;
        final int index = list.findIndexOfValue((String) newValue);
        if (index < 0 || !Settings.Secure.putIntForUser(mContext.getContentResolver(),
                Settings.Secure.STATUS_BAR_NOTIFICATION_ICON_LIMIT,
                Integer.parseInt((String) newValue), UserHandle.USER_CURRENT)) {
            return false;
        }
        list.setSummary(list.getEntries()[index]);
        return true;
    }

    /** The limit the status bar uses now: the user's choice, else the status bar default. */
    private int limit() {
        final int limit = Settings.Secure.getIntForUser(mContext.getContentResolver(),
                Settings.Secure.STATUS_BAR_NOTIFICATION_ICON_LIMIT, 0, UserHandle.USER_CURRENT);
        return limit > 0 ? limit : PeSystemUiDefaults.notificationIconLimit(mContext);
    }

    @Override
    public int getSliceHighlightMenuRes() {
        return R.string.menu_key_system;
    }
}
