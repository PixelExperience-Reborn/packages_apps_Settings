/*
 * SPDX-FileCopyrightText: PixelExperience-Reborn
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.pausepoint;

import android.content.Context;
import android.text.TextUtils;

import com.android.settings.R;
import com.android.settings.core.BasePreferenceController;

import java.util.ArrayList;
import java.util.List;

/**
 * The summaries of the pause point rows: the entry in Apps, the picked apps, the chosen pause
 * points and the saved reflections, told apart by the key of the preference.
 */
public class PePausePointSummaryController extends BasePreferenceController {
    static final String KEY_ENTRY = "pe_pause_point";
    static final String KEY_APPS = "pe_pause_point_apps";
    static final String KEY_TYPES = "pe_pause_point_types";
    static final String KEY_REFLECTIONS = "pe_pause_point_reflections";

    public PePausePointSummaryController(Context context, String key) {
        super(context, key);
    }

    @Override
    public int getAvailabilityStatus() {
        return AVAILABLE;
    }

    @Override
    public CharSequence getSummary() {
        switch (getPreferenceKey()) {
            case KEY_ENTRY:
                return entrySummary();
            case KEY_APPS:
                return appsSummary();
            case KEY_TYPES:
                return typesSummary();
            case KEY_REFLECTIONS:
                return reflectionsSummary();
            default:
                return null;
        }
    }

    private CharSequence entrySummary() {
        if (!PePausePoint.isEnabled(mContext)) {
            return mContext.getString(R.string.pe_pause_point_off);
        }
        final int count = PePausePoint.getPackages(mContext).size();
        return mContext.getResources().getQuantityString(R.plurals.pe_pause_point_on_apps,
                count, count);
    }

    private CharSequence appsSummary() {
        final int count = PePausePoint.getPackages(mContext).size();
        return count == 0 ? mContext.getString(R.string.pe_pause_point_apps_none)
                : mContext.getResources().getQuantityString(R.plurals.pe_pause_point_apps_count,
                        count, count);
    }

    private CharSequence typesSummary() {
        final List<String> names = new ArrayList<>();
        for (String type : PePausePoint.getChosenTypes(mContext)) {
            names.add(mContext.getString(PePausePoint.getTitleRes(type)));
        }
        return names.isEmpty() ? mContext.getString(R.string.pe_pause_point_types_none)
                : TextUtils.join(mContext.getString(R.string.pe_pause_point_list_separator),
                        names);
    }

    private CharSequence reflectionsSummary() {
        final int count = PePausePoint.getReflections(mContext).size();
        return count == 0 ? mContext.getString(R.string.pe_pause_point_reflections_none)
                : mContext.getResources().getQuantityString(
                        R.plurals.pe_pause_point_reflections_count, count, count);
    }
}
