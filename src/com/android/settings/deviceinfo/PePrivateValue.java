/*
 * SPDX-FileCopyrightText: PixelExperience-Reborn
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.deviceinfo;

import android.content.Context;
import android.text.TextUtils;
import android.view.View;
import android.widget.ImageView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.preference.Preference;
import androidx.preference.PreferenceGroup;
import androidx.preference.PreferenceViewHolder;

import com.android.settings.R;
import com.android.settingslib.Utils;

/**
 * A private value of the About phone screen (a phone number, an IMEI, the EID, the IP, Wi-Fi
 * MAC or Bluetooth address), hidden until the user asks to see it, so that it does not show on
 * a screenshot or a screen recording by chance.
 *
 * <p>Hidden, the row shows dots in place of the value and a closed eye at its end; a tap on the
 * row shows the value. A tap on the eye hides it again, as does a tap on a row that has nothing
 * else to do (a row that opens details, as the IMEI, opens them). The screen hides every value
 * again when it stops ({@link #hideAll}).
 *
 * <p>The preference of the row (its {@link Host}) hands every summary to it: a summary given as
 * a string resource is a status of the row (Unavailable, Unknown) and is always shown; a summary
 * given as text is the value. Long press copies a value only while it is shown, as the clipboard
 * shows what it copies.
 */
public final class PePrivateValue {

    /** The preference of a private value. */
    public interface Host {
        /** The private value of the row. */
        @NonNull
        PePrivateValue getPrivateValue();

        /**
         * Applies the state of the row to the preference itself (the methods of its superclass,
         * which the preference overrides to hand them to the private value).
         */
        void applyPrivateValue(@Nullable CharSequence summary, boolean copyingEnabled,
                boolean selectable);
    }

    /** What a hidden value shows. */
    private static final String MASK =
            "••••••••••••";

    private final Preference mPreference;
    private final Host mHost;
    private boolean mSelectable;
    private boolean mCopyingEnabled;
    private boolean mHasClickAction;
    @Nullable
    private CharSequence mSummary;
    private boolean mIsValue;
    private boolean mShown;

    /**
     * @param preference the row, once its own attributes are read (summary, selectable and
     *     copying keep their values from the preference XML)
     * @param host the same row
     * @param hasClickAction whether the row does something of its own once the value is shown
     */
    public PePrivateValue(@NonNull Preference preference, @NonNull Host host,
            boolean hasClickAction) {
        mPreference = preference;
        mHost = host;
        mSelectable = preference.isSelectable();
        mCopyingEnabled = preference.isCopyingEnabled();
        mHasClickAction = hasClickAction;
        mSummary = preference.getSummary();
        preference.setWidgetLayoutResource(R.layout.pe_private_value_widget);
    }

    /** Sets the value of the row; it stays hidden until the user shows it. */
    public void setValue(@Nullable CharSequence value) {
        mSummary = value;
        mIsValue = !TextUtils.isEmpty(value);
        apply();
    }

    /** Sets a status of the row in place of a value (Unavailable, Unknown); it is not hidden. */
    public void setStatus(@Nullable CharSequence status) {
        mSummary = status;
        mIsValue = false;
        apply();
    }

    /** Whether long press copies the value, once it is shown. */
    public void setCopyingEnabled(boolean enabled) {
        mCopyingEnabled = enabled;
        apply();
    }

    /** Whether the row can be tapped when it has no value to show. */
    public void setSelectable(boolean selectable) {
        mSelectable = selectable;
        apply();
    }

    /** Whether the row does something of its own (opens details) once the value is shown. */
    public void setHasClickAction(boolean hasClickAction) {
        mHasClickAction = hasClickAction;
    }

    /** Whether the row has a value that is hidden now. */
    public boolean isHidden() {
        return mIsValue && !mShown;
    }

    /** Shows or hides the value of the row. */
    public void setShown(boolean shown) {
        if (mShown != shown) {
            mShown = shown;
            apply();
        }
    }

    /**
     * Handles a tap on the row.
     *
     * @param rowHasAction whether the row has an action of its own besides the one given to the
     *     constructor or {@link #setHasClickAction} (a click listener)
     * @return true when the tap showed or hid the value; false when the row does its own action
     */
    public boolean onClick(boolean rowHasAction) {
        if (isHidden()) {
            setShown(true);
            return true;
        }
        if (mIsValue && !rowHasAction && !mHasClickAction) {
            setShown(false);
            return true;
        }
        return false;
    }

    /** Binds the eye at the end of the row and what accessibility services read. */
    public void onBindViewHolder(@NonNull PreferenceViewHolder holder) {
        Context context = mPreference.getContext();
        View summary = holder.findViewById(android.R.id.summary);
        if (summary != null) {
            summary.setContentDescription(
                    isHidden() ? context.getString(R.string.pe_private_value_hidden) : null);
        }
        View frame = holder.findViewById(android.R.id.widget_frame);
        if (frame != null) {
            frame.setVisibility(mIsValue ? View.VISIBLE : View.GONE);
        }
        View view = holder.findViewById(R.id.pe_private_value_toggle);
        if (!(view instanceof ImageView)) {
            return;
        }
        ImageView toggle = (ImageView) view;
        toggle.setImageResource(mShown
                ? R.drawable.pe_ic_private_value_shown : R.drawable.pe_ic_private_value_hidden);
        toggle.setImageTintList(Utils.getColorAttr(context,
                mShown ? android.R.attr.colorAccent : android.R.attr.textColorSecondary));
        toggle.setContentDescription(context.getString(
                mShown ? R.string.pe_private_value_hide : R.string.pe_private_value_show));
        toggle.setOnClickListener(v -> setShown(!mShown));
    }

    private void apply() {
        boolean hidden = isHidden();
        mHost.applyPrivateValue(hidden ? MASK : mSummary, mCopyingEnabled && !hidden,
                mSelectable || mIsValue);
    }

    /** Hides every private value of the screen again, as when it was opened. */
    public static void hideAll(@Nullable PreferenceGroup group) {
        if (group == null) {
            return;
        }
        for (int i = 0; i < group.getPreferenceCount(); i++) {
            Preference preference = group.getPreference(i);
            if (preference instanceof Host) {
                ((Host) preference).getPrivateValue().setShown(false);
            } else if (preference instanceof PreferenceGroup) {
                hideAll((PreferenceGroup) preference);
            }
        }
    }
}
