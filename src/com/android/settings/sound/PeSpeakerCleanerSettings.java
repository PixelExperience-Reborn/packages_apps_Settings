/*
 * SPDX-FileCopyrightText: PixelExperience-Reborn
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.sound;

import android.app.settings.SettingsEnums;

import com.android.settings.R;
import com.android.settings.dashboard.DashboardFragment;
import com.android.settings.search.BaseSearchIndexProvider;
import com.android.settingslib.search.SearchIndexable;

/**
 * Sound > Clear speaker: plays a low tone through the phone's speaker at full volume for 30
 * seconds, which pushes water and dust out through the grille while the user shakes the phone
 * with the speaker facing down.
 */
@SearchIndexable
public class PeSpeakerCleanerSettings extends DashboardFragment {
    private static final String TAG = "PeSpeakerCleaner";
    private static final String KEY_CLEANER = "pe_speaker_cleaner";

    @Override
    public int getMetricsCategory() {
        return SettingsEnums.SOUND;
    }

    @Override
    protected String getLogTag() {
        return TAG;
    }

    @Override
    protected int getPreferenceScreenResId() {
        return R.xml.pe_speaker_cleaner_settings;
    }

    /** The sound stops once the page is no longer shown, the screen turned off included. */
    @Override
    public void onStop() {
        final SpeakerCleanerPreference cleaner = findPreference(KEY_CLEANER);
        if (cleaner != null) {
            cleaner.stop();
        }
        super.onStop();
    }

    public static final BaseSearchIndexProvider SEARCH_INDEX_DATA_PROVIDER =
            new BaseSearchIndexProvider(R.xml.pe_speaker_cleaner_settings);
}
