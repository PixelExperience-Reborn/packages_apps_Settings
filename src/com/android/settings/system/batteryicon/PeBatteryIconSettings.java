/*
 * SPDX-FileCopyrightText: PixelExperience-Reborn
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.system.batteryicon;

import android.app.settings.SettingsEnums;
import android.content.Context;
import android.database.ContentObserver;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;

import androidx.annotation.VisibleForTesting;
import androidx.preference.Preference;

import com.android.settings.R;
import com.android.settings.dashboard.DashboardFragment;
import com.android.settings.search.BaseSearchIndexProvider;
import com.android.settingslib.search.SearchIndexable;
import com.android.settingslib.widget.SelectorWithWidgetPreference;

/**
 * System > Status bar > Status bar icons > Battery: the look of the battery level and the place of
 * the percentage. Every part of the page shows the settings of {@link PeBatteryIcon} and is
 * updated when they change, whoever changes them.
 */
@SearchIndexable
public class PeBatteryIconSettings extends DashboardFragment
        implements SelectorWithWidgetPreference.OnClickListener {
    private static final String TAG = "PeBatteryIconSettings";

    @VisibleForTesting
    static final String KEY_PREVIEW = "pe_battery_icon_preview";
    @VisibleForTesting
    static final String KEY_STYLE = "pe_battery_icon_style";
    @VisibleForTesting
    static final String KEY_PERCENT = "pe_battery_icon_percent";
    @VisibleForTesting
    static final String KEY_FOOTER = "pe_battery_icon_footer";
    /** The key of the choice for each PERCENT_ value of {@link PeBatteryIcon}. */
    @VisibleForTesting
    static final String[] KEY_PERCENTS = {"pe_battery_icon_percent_none",
            "pe_battery_icon_percent_inside", "pe_battery_icon_percent_beside"};

    private final ContentObserver mObserver =
            new ContentObserver(new Handler(Looper.getMainLooper())) {
                @Override
                public void onChange(boolean selfChange) {
                    updatePreferenceStates();
                }
            };

    @Override
    public int getMetricsCategory() {
        return SettingsEnums.SETTINGS_SYSTEM_CATEGORY;
    }

    @Override
    protected int getPreferenceScreenResId() {
        return R.xml.pe_battery_icon_settings;
    }

    @Override
    protected String getLogTag() {
        return TAG;
    }

    @Override
    public void onCreatePreferences(Bundle savedInstanceState, String rootKey) {
        super.onCreatePreferences(savedInstanceState, rootKey);
        findPreference(KEY_STYLE).setOnPreferenceChangeListener((preference, style) -> {
            PeBatteryIcon.setStyle(preference.getContext(), (Integer) style);
            return true;
        });
        for (String key : KEY_PERCENTS) {
            final SelectorWithWidgetPreference percent = findPreference(key);
            percent.setOnClickListener(this);
        }
    }

    @Override
    public void onStart() {
        super.onStart();
        for (Uri uri : PeBatteryIcon.uris()) {
            getContentResolver().registerContentObserver(uri, false, mObserver);
        }
    }

    @Override
    public void onStop() {
        getContentResolver().unregisterContentObserver(mObserver);
        super.onStop();
    }

    @Override
    public void onRadioButtonClicked(SelectorWithWidgetPreference emitter) {
        for (int percent = 0; percent < KEY_PERCENTS.length; percent++) {
            if (KEY_PERCENTS[percent].equals(emitter.getKey())) {
                PeBatteryIcon.setPercent(getPrefContext(), percent);
            }
        }
        updatePreferenceStates();
    }

    @Override
    protected void updatePreferenceStates() {
        super.updatePreferenceStates();
        final Context context = getPrefContext();
        final int style = PeBatteryIcon.style(context);
        final int percent = PeBatteryIcon.percent(context);

        final PeBatteryIconPreviewPreference preview = findPreference(KEY_PREVIEW);
        preview.setLook(style, percent);
        final PeBatteryIconStylePreference styles = findPreference(KEY_STYLE);
        styles.setStyle(style);
        // Without an icon there is only one place for the digits.
        findPreference(KEY_PERCENT).setVisible(style != PeBatteryIcon.STYLE_PERCENT_ONLY);
        for (int i = 0; i < KEY_PERCENTS.length; i++) {
            final SelectorWithWidgetPreference choice = findPreference(KEY_PERCENTS[i]);
            choice.setChecked(i == percent);
        }
        final Preference footer = findPreference(KEY_FOOTER);
        footer.setTitle(switch (style) {
            case PeBatteryIcon.STYLE_RING -> R.string.pe_battery_icon_footer_ring;
            case PeBatteryIcon.STYLE_PERCENT_ONLY -> R.string.pe_battery_icon_footer_percent_only;
            default -> R.string.pe_battery_icon_footer_battery;
        });
    }

    public static final BaseSearchIndexProvider SEARCH_INDEX_DATA_PROVIDER =
            new BaseSearchIndexProvider(R.xml.pe_battery_icon_settings);
}
