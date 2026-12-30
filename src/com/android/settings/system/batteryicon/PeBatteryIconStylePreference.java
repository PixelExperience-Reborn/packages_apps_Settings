/*
 * SPDX-FileCopyrightText: PixelExperience-Reborn
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.system.batteryicon;

import android.content.Context;
import android.graphics.Typeface;
import android.util.AttributeSet;
import android.view.View;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.preference.Preference;
import androidx.preference.PreferenceViewHolder;

import com.android.settings.R;
import com.android.settingslib.widget.GroupSectionDividerMixin;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.button.MaterialButtonToggleGroup;

/**
 * The three looks of the battery level as connected buttons, each with its picture over its name.
 * The layout is the one of SegmentedButtonPreference of SettingsLib. That class gives every icon a
 * square of 24dp, too small for a battery, so the buttons are set up here.
 *
 * <p>A tap calls the change listener with the style, an Integer.
 */
public class PeBatteryIconStylePreference extends Preference implements GroupSectionDividerMixin {
    /** How high the battery is, and the side of the square that holds each picture. */
    private static final float ICON_HEIGHT_DP = 16.5f;
    private static final int ICON_BOX_DP = 34;

    /** The buttons in their order: what each one is for and the level its picture shows. */
    private static final int[] STYLES = {PeBatteryIcon.STYLE_BATTERY, PeBatteryIcon.STYLE_RING,
            PeBatteryIcon.STYLE_PERCENT_ONLY};
    private static final int[] LEVELS = {60, 68, PeBatteryIconDrawable.SAMPLE_LEVEL};
    private static final int[] LABELS = {
            com.android.settingslib.widget.preference.segmentedbutton.R.id.button_1_text,
            com.android.settingslib.widget.preference.segmentedbutton.R.id.button_2_text,
            com.android.settingslib.widget.preference.segmentedbutton.R.id.button_3_text};

    private int mStyle = PeBatteryIcon.STYLE_BATTERY;

    public PeBatteryIconStylePreference(@NonNull Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        setLayoutResource(com.android.settingslib.widget.preference.segmentedbutton.R.layout
                .settingslib_expressive_preference_segmentedbutton);
        setSelectable(false);
        setPersistent(false);
    }

    void setStyle(int style) {
        if (style != mStyle) {
            mStyle = style;
            notifyChanged();
        }
    }

    @Override
    public void onBindViewHolder(@NonNull PreferenceViewHolder holder) {
        super.onBindViewHolder(holder);
        holder.setDividerAllowedAbove(false);
        holder.setDividerAllowedBelow(false);

        final MaterialButtonToggleGroup group = (MaterialButtonToggleGroup) holder.findViewById(
                com.android.settingslib.widget.preference.segmentedbutton.R.id.button_group);
        group.clearOnButtonCheckedListeners();
        group.setVisibility(View.VISIBLE);
        final float density = getContext().getResources().getDisplayMetrics().density;
        for (int i = 0; i < STYLES.length; i++) {
            final boolean checked = STYLES[i] == mStyle;
            final String name = getContext().getString(PeBatteryIcon.styleLabel(STYLES[i]));

            final MaterialButton button = (MaterialButton) group.getChildAt(i);
            if (button.getIcon() == null) {
                button.setIconSize(Math.round(ICON_BOX_DP * density));
                button.setIcon(new PeBatteryIconDrawable(getContext(), STYLES[i],
                        PeBatteryIcon.PERCENT_NONE, PeBatteryIconDrawable.STATE_NORMAL, LEVELS[i],
                        ICON_HEIGHT_DP, false /* light */));
                button.setContentDescription(name);
                button.setVisibility(View.VISIBLE);
            }
            if (checked) {
                group.check(button.getId());
            }

            final TextView label = (TextView) holder.findViewById(LABELS[i]);
            label.setText(name);
            label.setTypeface(Typeface.create(label.getTypeface(),
                    checked ? Typeface.BOLD : Typeface.NORMAL));
            label.setVisibility(View.VISIBLE);
        }
        group.addOnButtonCheckedListener((view, checkedId, isChecked) -> {
            // The button that was checked before reports that it no longer is.
            final int style = STYLES[view.indexOfChild(view.findViewById(checkedId))];
            if (isChecked && style != mStyle && callChangeListener(style)) {
                setStyle(style);
            }
        });
    }
}
