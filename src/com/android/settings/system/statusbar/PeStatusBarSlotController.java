/*
 * SPDX-FileCopyrightText: PixelExperience-Reborn
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.system.statusbar;

import android.content.Context;
import android.content.pm.PackageManager;
import android.os.UserHandle;
import android.provider.Settings;
import android.text.TextUtils;
import android.util.ArraySet;

import androidx.annotation.VisibleForTesting;

import com.android.settings.R;
import com.android.settings.core.TogglePreferenceController;

import java.util.Arrays;

/**
 * A system icon of the status bar the user can hide: the switch of the preference
 * "pe_status_bar_icon_<slot>" shows the icon of that status bar slot while on. Hidden slots are
 * kept, comma separated, in Settings.Secure icon_blacklist of the current user, which SystemUI
 * follows for every slot (the Wi-Fi, mobile and airplane icons included). While that setting is
 * unset, SystemUI hides its default slots (the headset and rotation icons).
 */
public class PeStatusBarSlotController extends TogglePreferenceController {
    @VisibleForTesting
    static final String ICON_HIDE_LIST = "icon_blacklist";
    @VisibleForTesting
    static final String KEY_PREFIX = "pe_status_bar_icon_";

    private final String mSlot;

    public PeStatusBarSlotController(Context context, String key) {
        super(context, key);
        mSlot = key.startsWith(KEY_PREFIX) ? key.substring(KEY_PREFIX.length()) : key;
    }

    @Override
    public int getAvailabilityStatus() {
        final PackageManager pm = mContext.getPackageManager();
        switch (mSlot) {
            case "nfc":
                return pm.hasSystemFeature(PackageManager.FEATURE_NFC)
                        ? AVAILABLE : UNSUPPORTED_ON_DEVICE;
            case "mobile":
            case "volte":
                return pm.hasSystemFeature(PackageManager.FEATURE_TELEPHONY)
                        ? AVAILABLE : UNSUPPORTED_ON_DEVICE;
            case "bluetooth":
                return pm.hasSystemFeature(PackageManager.FEATURE_BLUETOOTH)
                        ? AVAILABLE : UNSUPPORTED_ON_DEVICE;
            case "wifi":
            case "hotspot":
                return pm.hasSystemFeature(PackageManager.FEATURE_WIFI)
                        ? AVAILABLE : UNSUPPORTED_ON_DEVICE;
            case "managed_profile":
                return pm.hasSystemFeature(PackageManager.FEATURE_MANAGED_USERS)
                        ? AVAILABLE : UNSUPPORTED_ON_DEVICE;
            default:
                return AVAILABLE;
        }
    }

    @Override
    public boolean isChecked() {
        return !hiddenSlots().contains(mSlot);
    }

    @Override
    public boolean setChecked(boolean isChecked) {
        final ArraySet<String> hidden = hiddenSlots();
        if (isChecked) {
            hidden.remove(mSlot);
        } else {
            hidden.add(mSlot);
        }
        return Settings.Secure.putStringForUser(mContext.getContentResolver(), ICON_HIDE_LIST,
                TextUtils.join(",", hidden), UserHandle.USER_CURRENT);
    }

    /** The slots the status bar hides now, as SystemUI reads them. */
    private ArraySet<String> hiddenSlots() {
        final String value = Settings.Secure.getStringForUser(mContext.getContentResolver(),
                ICON_HIDE_LIST, UserHandle.USER_CURRENT);
        final ArraySet<String> hidden = new ArraySet<>(value == null
                ? Arrays.asList(PeSystemUiDefaults.hiddenSlots(mContext))
                : Arrays.asList(value.split(",")));
        hidden.remove("");
        return hidden;
    }

    @Override
    public int getSliceHighlightMenuRes() {
        return R.string.menu_key_system;
    }
}
