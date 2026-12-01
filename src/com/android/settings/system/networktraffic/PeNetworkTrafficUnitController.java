/*
 * SPDX-FileCopyrightText: PixelExperience-Reborn
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.system.networktraffic;

import android.content.Context;

import androidx.preference.ListPreference;
import androidx.preference.Preference;

import com.android.settings.core.BasePreferenceController;

/** The unit of the network speed indicator: bytes (0) or bits (1) per second. */
public class PeNetworkTrafficUnitController extends BasePreferenceController
        implements Preference.OnPreferenceChangeListener {

    public PeNetworkTrafficUnitController(Context context, String key) {
        super(context, key);
    }

    @Override
    public int getAvailabilityStatus() {
        return AVAILABLE;
    }

    @Override
    public void updateState(Preference preference) {
        super.updateState(preference);
        ListPreference list = (ListPreference) preference;
        list.setValue(String.valueOf(PeNetworkTraffic.get(mContext, PeNetworkTraffic.UNIT)));
        list.setSummary(list.getEntry());
    }

    @Override
    public boolean onPreferenceChange(Preference preference, Object newValue) {
        ListPreference list = (ListPreference) preference;
        int index = list.findIndexOfValue((String) newValue);
        if (index < 0 || !PeNetworkTraffic.put(mContext, PeNetworkTraffic.UNIT,
                Integer.parseInt((String) newValue))) {
            return false;
        }
        list.setSummary(list.getEntries()[index]);
        return true;
    }
}
