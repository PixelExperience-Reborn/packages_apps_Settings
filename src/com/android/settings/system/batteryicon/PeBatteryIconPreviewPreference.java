/*
 * SPDX-FileCopyrightText: PixelExperience-Reborn
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.system.batteryicon;

import android.content.Context;
import android.content.res.Configuration;
import android.util.AttributeSet;
import android.widget.ImageView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.preference.Preference;
import androidx.preference.PreferenceViewHolder;

import com.android.settings.R;

/**
 * The preview of the Battery page: the chosen look of the battery level among the icons of the
 * status bar, then on its own in each state it shows.
 */
public class PeBatteryIconPreviewPreference extends Preference {
    /** How high the battery is, in dp: in the status bar of the preview, and in the states. */
    private static final float BAR_HEIGHT = 17f;
    private static final float STATE_HEIGHT = 19.5f;
    /** With digits beside the icon: four of them have to fit in a row. */
    private static final float WIDE_STATE_HEIGHT = 16f;

    private int mStyle;
    private int mPercent;

    public PeBatteryIconPreviewPreference(@NonNull Context context,
            @Nullable AttributeSet attrs) {
        super(context, attrs);
        setLayoutResource(R.layout.pe_battery_icon_preview);
        setSelectable(false);
        setPersistent(false);
    }

    void setLook(int style, int percent) {
        if (style != mStyle || percent != mPercent) {
            mStyle = style;
            mPercent = percent;
            notifyChanged();
        }
    }

    @Override
    public void onBindViewHolder(@NonNull PreferenceViewHolder holder) {
        super.onBindViewHolder(holder);
        final boolean light = (getContext().getResources().getConfiguration().uiMode
                & Configuration.UI_MODE_NIGHT_MASK) != Configuration.UI_MODE_NIGHT_YES;
        final float height = mStyle != PeBatteryIcon.STYLE_PERCENT_ONLY
                && mPercent == PeBatteryIcon.PERCENT_BESIDE ? WIDE_STATE_HEIGHT : STATE_HEIGHT;

        // The status bar of the preview is black in both themes.
        show(holder, R.id.pe_battery_icon_preview_bar, PeBatteryIconDrawable.STATE_NORMAL,
                PeBatteryIconDrawable.SAMPLE_LEVEL, BAR_HEIGHT, false);
        show(holder, R.id.pe_battery_icon_preview_normal, PeBatteryIconDrawable.STATE_NORMAL,
                PeBatteryIconDrawable.SAMPLE_LEVEL, height, light);
        show(holder, R.id.pe_battery_icon_preview_charging, PeBatteryIconDrawable.STATE_CHARGING,
                PeBatteryIconDrawable.SAMPLE_LEVEL, height, light);
        show(holder, R.id.pe_battery_icon_preview_saver,
                PeBatteryIconDrawable.STATE_BATTERY_SAVER, PeBatteryIconDrawable.SAMPLE_LEVEL,
                height, light);
        show(holder, R.id.pe_battery_icon_preview_low, PeBatteryIconDrawable.STATE_NORMAL,
                PeBatteryIconDrawable.SAMPLE_LOW_LEVEL, height, light);
    }

    private void show(PreferenceViewHolder holder, int id, int state, int level, float height,
            boolean light) {
        ((ImageView) holder.findViewById(id)).setImageDrawable(new PeBatteryIconDrawable(
                getContext(), mStyle, mPercent, state, level, height, light));
    }
}
