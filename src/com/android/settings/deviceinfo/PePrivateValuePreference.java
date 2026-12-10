/*
 * SPDX-FileCopyrightText: PixelExperience-Reborn
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.deviceinfo;

import android.content.Context;
import android.util.AttributeSet;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.preference.Preference;
import androidx.preference.PreferenceViewHolder;

/**
 * A row of the About phone screen with a private value (see {@link PePrivateValue}): its
 * summary is hidden until the user shows it.
 *
 * <p>The controllers fill it as any preference: a summary given as text is the value, one
 * given as a string resource is a status of the row. A click listener set on it runs once the
 * value is shown.
 */
public class PePrivateValuePreference extends Preference implements PePrivateValue.Host {

    // Null while the constructor of Preference runs: the overrides below act as Preference then.
    private final PePrivateValue mPrivateValue;
    @Nullable
    private OnPreferenceClickListener mClickListener;

    public PePrivateValuePreference(@NonNull Context context) {
        this(context, null);
    }

    public PePrivateValuePreference(@NonNull Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        mPrivateValue = new PePrivateValue(this, this, false /* hasClickAction */);
        super.setOnPreferenceClickListener(this::onRowClick);
    }

    @Override
    @NonNull
    public PePrivateValue getPrivateValue() {
        return mPrivateValue;
    }

    @Override
    public void applyPrivateValue(@Nullable CharSequence summary, boolean copyingEnabled,
            boolean selectable) {
        super.setSummary(summary);
        super.setCopyingEnabled(copyingEnabled);
        super.setSelectable(selectable);
        // The eye and the accessibility text follow the state even when the summary is the same.
        notifyChanged();
    }

    @Override
    public void setSummary(@Nullable CharSequence summary) {
        if (mPrivateValue == null) {
            super.setSummary(summary);
            return;
        }
        mPrivateValue.setValue(summary);
    }

    @Override
    public void setSummary(int summaryResId) {
        if (mPrivateValue == null) {
            super.setSummary(summaryResId);
            return;
        }
        mPrivateValue.setStatus(getContext().getString(summaryResId));
    }

    @Override
    public void setCopyingEnabled(boolean enabled) {
        if (mPrivateValue == null) {
            super.setCopyingEnabled(enabled);
            return;
        }
        mPrivateValue.setCopyingEnabled(enabled);
    }

    @Override
    public void setSelectable(boolean selectable) {
        if (mPrivateValue == null) {
            super.setSelectable(selectable);
            return;
        }
        mPrivateValue.setSelectable(selectable);
    }

    @Override
    public void setOnPreferenceClickListener(@Nullable OnPreferenceClickListener listener) {
        if (mPrivateValue == null) {
            super.setOnPreferenceClickListener(listener);
            return;
        }
        mClickListener = listener;
    }

    @Override
    public void onBindViewHolder(@NonNull PreferenceViewHolder holder) {
        super.onBindViewHolder(holder);
        mPrivateValue.onBindViewHolder(holder);
    }

    private boolean onRowClick(@NonNull Preference preference) {
        OnPreferenceClickListener listener = mClickListener;
        if (mPrivateValue.onClick(listener != null)) {
            return true;
        }
        return listener != null && listener.onPreferenceClick(preference);
    }
}
